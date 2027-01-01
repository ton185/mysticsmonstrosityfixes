package com.name.mysticmonstrosityfixes.process_memory;

import com.sun.jna.platform.mac.SystemB;

/**
 * macOS process memory provider. The physical footprint from proc_pid_rusage is the figure
 * Activity Monitor shows as Memory; it includes compressed (swapped) memory. When that call is
 * unavailable, the resident size from proc_pidinfo is used instead.
 */
final class MacProcessMemory {
    private MacProcessMemory() {
    }

    static long query() {
        try {
            SystemB libc = SystemB.INSTANCE;
            int pid = libc.getpid();
            SystemB.RUsageInfoV2 usage = new SystemB.RUsageInfoV2();
            if (libc.proc_pid_rusage(pid, SystemB.RUSAGE_INFO_V2, usage) == 0) {
                usage.read();
                if (usage.ri_phys_footprint > 0L) {
                    return usage.ri_phys_footprint;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            SystemB libc = SystemB.INSTANCE;
            int pid = libc.getpid();
            SystemB.ProcTaskInfo info = new SystemB.ProcTaskInfo();
            int size = info.size();
            if (libc.proc_pidinfo(pid, SystemB.PROC_PIDTASKINFO, 0L, info, size) == size) {
                info.read();
                if (info.pti_resident_size > 0L) {
                    return info.pti_resident_size;
                }
            }
        } catch (Throwable ignored) {
        }
        return -1L;
    }
}
