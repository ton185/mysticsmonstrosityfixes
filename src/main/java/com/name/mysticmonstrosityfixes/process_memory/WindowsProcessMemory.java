package com.name.mysticmonstrosityfixes.process_memory;

import com.sun.jna.Native;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.BaseTSD.DWORD_PTR;
import com.sun.jna.platform.win32.BaseTSD.SIZE_T;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Pdh;
import com.sun.jna.platform.win32.PdhUtil;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinNT.HANDLEByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Windows process memory provider. The working set is the memory currently resident in RAM and
 * the commit charge (PrivateUsage) is the private memory committed across RAM and the page file.
 * Subtracting the private working set leaves the private bytes that are paged out; adding those
 * to the full working set gives the whole-process total without counting resident pages twice.
 * PROCESS_MEMORY_COUNTERS_EX2 exposes the private working set on current Windows versions; the
 * Process performance counter is used when an older version leaves it empty. Every native call is
 * best-effort and returns no data on failure.
 */
final class WindowsProcessMemory {
    private static final int PERF_DETAIL_WIZARD = 100;
    private static final int PDH_STATUS_VALID = 0;
    private static final int PDH_STATUS_NEW = 1;
    private static final Map<String, String> LOCALIZED_NAMES = new HashMap<>();

    private WindowsProcessMemory() {
    }

    public interface Psapi extends StdCallLibrary {
        Psapi INSTANCE = Native.load("psapi", Psapi.class, W32APIOptions.DEFAULT_OPTIONS);

        int GetProcessMemoryInfo(HANDLE process, Structure counters, int cb);
    }

    public static class PROCESS_MEMORY_COUNTERS_EX extends Structure {
        public int cb;
        public int PageFaultCount;
        public SIZE_T PeakWorkingSetSize = new SIZE_T();
        public SIZE_T WorkingSetSize = new SIZE_T();
        public SIZE_T QuotaPeakPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaPeakNonPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaNonPagedPoolUsage = new SIZE_T();
        public SIZE_T PagefileUsage = new SIZE_T();
        public SIZE_T PeakPagefileUsage = new SIZE_T();
        public SIZE_T PrivateUsage = new SIZE_T();

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                    "cb",
                    "PageFaultCount",
                    "PeakWorkingSetSize",
                    "WorkingSetSize",
                    "QuotaPeakPagedPoolUsage",
                    "QuotaPagedPoolUsage",
                    "QuotaPeakNonPagedPoolUsage",
                    "QuotaNonPagedPoolUsage",
                    "PagefileUsage",
                    "PeakPagefileUsage",
                    "PrivateUsage");
        }
    }

    public static class PROCESS_MEMORY_COUNTERS_EX2 extends Structure {
        public int cb;
        public int PageFaultCount;
        public SIZE_T PeakWorkingSetSize = new SIZE_T();
        public SIZE_T WorkingSetSize = new SIZE_T();
        public SIZE_T QuotaPeakPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaPeakNonPagedPoolUsage = new SIZE_T();
        public SIZE_T QuotaNonPagedPoolUsage = new SIZE_T();
        public SIZE_T PagefileUsage = new SIZE_T();
        public SIZE_T PeakPagefileUsage = new SIZE_T();
        public SIZE_T PrivateUsage = new SIZE_T();
        public SIZE_T PrivateWorkingSetSize = new SIZE_T();
        public long SharedCommitUsage;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                    "cb",
                    "PageFaultCount",
                    "PeakWorkingSetSize",
                    "WorkingSetSize",
                    "QuotaPeakPagedPoolUsage",
                    "QuotaPagedPoolUsage",
                    "QuotaPeakNonPagedPoolUsage",
                    "QuotaNonPagedPoolUsage",
                    "PagefileUsage",
                    "PeakPagefileUsage",
                    "PrivateUsage",
                    "PrivateWorkingSetSize",
                    "SharedCommitUsage");
        }
    }

    private record Counters(long workingSet, long privateUsage, long privateWorkingSet) {
    }

    static long query() {
        try {
            HANDLE process = Kernel32.INSTANCE.GetCurrentProcess();
            Counters counters = readEx2(process);
            if (counters == null) {
                counters = readEx(process);
            }
            if (counters == null || counters.workingSet <= 0L) {
                return -1L;
            }
            long privateWorkingSet = counters.privateWorkingSet;
            if (privateWorkingSet <= 0L) {
                privateWorkingSet = privateWorkingSetFromPdh();
            }
            if (privateWorkingSet > 0L && privateWorkingSet <= counters.workingSet) {
                long pagedOut = counters.privateUsage - privateWorkingSet;
                return pagedOut > 0L ? counters.workingSet + pagedOut : counters.workingSet;
            }
            // Without the private working set, at least count committed private memory above the
            // resident set; using working set + commit would count resident private pages twice.
            return Math.max(counters.workingSet, counters.privateUsage);
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static Counters readEx2(HANDLE process) {
        try {
            PROCESS_MEMORY_COUNTERS_EX2 counters = new PROCESS_MEMORY_COUNTERS_EX2();
            counters.cb = counters.size();
            if (Psapi.INSTANCE.GetProcessMemoryInfo(process, counters, counters.cb) == 0) {
                return null;
            }
            counters.read();
            long workingSet = counters.WorkingSetSize.longValue();
            if (workingSet <= 0L) {
                return null;
            }
            return new Counters(
                    workingSet,
                    counters.PrivateUsage.longValue(),
                    counters.PrivateWorkingSetSize.longValue());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Counters readEx(HANDLE process) {
        try {
            PROCESS_MEMORY_COUNTERS_EX counters = new PROCESS_MEMORY_COUNTERS_EX();
            counters.cb = counters.size();
            if (Psapi.INSTANCE.GetProcessMemoryInfo(process, counters, counters.cb) == 0) {
                return null;
            }
            counters.read();
            long workingSet = counters.WorkingSetSize.longValue();
            if (workingSet <= 0L) {
                return null;
            }
            return new Counters(workingSet, counters.PrivateUsage.longValue(), 0L);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Reads the current process's "Working Set - Private" performance counter. This is only needed
     * on Windows versions whose GetProcessMemoryInfo does not fill PrivateWorkingSetSize.
     */
    private static long privateWorkingSetFromPdh() {
        try {
            String object = localizedName("Process");
            String idCounter = localizedName("ID Process");
            String privateCounter = localizedName("Working Set - Private");
            if (object == null || idCounter == null || privateCounter == null) {
                return -1L;
            }
            PdhUtil.PdhEnumObjectItems items =
                    PdhUtil.PdhEnumObjectItems(null, null, object, PERF_DETAIL_WIZARD);
            if (items.getInstances().isEmpty()) {
                return -1L;
            }
            HANDLEByReference queryRef = new HANDLEByReference();
            if (Pdh.INSTANCE.PdhOpenQuery(null, new DWORD_PTR(0), queryRef) != 0) {
                return -1L;
            }
            HANDLE query = queryRef.getValue();
            try {
                List<InstanceCounters> counters = new ArrayList<>();
                for (String instance : items.getInstances()) {
                    if ("_Total".equals(instance)) {
                        continue;
                    }
                    HANDLEByReference idRef = new HANDLEByReference();
                    String idPath = "\\" + object + "(" + instance + ")\\" + idCounter;
                    if (Pdh.INSTANCE.PdhAddCounter(query, idPath, new DWORD_PTR(0), idRef) != 0) {
                        continue;
                    }
                    HANDLEByReference privateRef = new HANDLEByReference();
                    String privatePath = "\\" + object + "(" + instance + ")\\" + privateCounter;
                    if (Pdh.INSTANCE.PdhAddCounter(
                            query, privatePath, new DWORD_PTR(0), privateRef) != 0) {
                        continue;
                    }
                    counters.add(new InstanceCounters(idRef.getValue(), privateRef.getValue()));
                }
                if (counters.isEmpty() || Pdh.INSTANCE.PdhCollectQueryData(query) != 0) {
                    return -1L;
                }
                int pid = Kernel32.INSTANCE.GetCurrentProcessId();
                for (InstanceCounters pair : counters) {
                    if (rawValue(pair.idProcess) == pid) {
                        return rawValue(pair.privateWorkingSet);
                    }
                }
            } finally {
                Pdh.INSTANCE.PdhCloseQuery(query);
            }
        } catch (Throwable ignored) {
        }
        return -1L;
    }

    private static long rawValue(HANDLE counter) {
        Pdh.PDH_RAW_COUNTER raw = new Pdh.PDH_RAW_COUNTER();
        if (Pdh.INSTANCE.PdhGetRawCounterValue(counter, null, raw) == 0
                && (raw.CStatus == PDH_STATUS_VALID || raw.CStatus == PDH_STATUS_NEW)) {
            return raw.FirstValue;
        }
        return -1L;
    }

    private record InstanceCounters(HANDLE idProcess, HANDLE privateWorkingSet) {
    }

    /**
     * Resolves the localized performance object and counter names by their locale-independent
     * English names, so the counters can be read on non-English Windows installs.
     */
    private static String localizedName(String englishName) {
        if (LOCALIZED_NAMES.containsKey(englishName)) {
            return LOCALIZED_NAMES.get(englishName);
        }
        String name = null;
        try {
            int index = PdhUtil.PdhLookupPerfIndexByEnglishName(englishName);
            if (index > 0) {
                String localized = PdhUtil.PdhLookupPerfNameByIndex(null, index);
                if (localized != null && !localized.isBlank()) {
                    name = localized;
                }
            }
        } catch (Throwable ignored) {
        }
        if (name != null) {
            LOCALIZED_NAMES.put(englishName, name);
        }
        return name;
    }
}
