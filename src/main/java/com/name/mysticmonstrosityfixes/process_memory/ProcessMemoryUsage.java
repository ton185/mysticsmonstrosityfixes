package com.name.mysticmonstrosityfixes.process_memory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Reads the memory used by the whole Java process for the F3 debug line. Unlike the heap figures
 * vanilla prints, this includes off-heap and native memory and memory paged out to swap or the
 * page file. Windows adds the working set to private bytes that are not currently resident,
 * Linux adds VmRSS and VmSwap from /proc/self/status, and macOS uses the physical footprint,
 * which includes compressed memory. Every source is best-effort: a failure omits the line
 * instead of surfacing an error in the debug screen.
 */
public final class ProcessMemoryUsage {
    private static final long REFRESH_NANOS = 5_00_000_000L;
    private static final long KILOBYTE = 1024L;
    private static final long MEGABYTE = 1024L * 1024L;
    private static final String OS_NAME = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    private static final boolean WINDOWS = OS_NAME.startsWith("windows");
    private static final boolean LINUX = OS_NAME.contains("linux");
    private static final boolean MAC = OS_NAME.contains("mac") || OS_NAME.contains("darwin");

    private static String cachedLine;
    private static long nextRefreshNanos;

    private ProcessMemoryUsage() {
    }

    /**
     * @return the formatted debug line, or null when process memory cannot be read
     */
    public static synchronized String debugLine() {
        long now = System.nanoTime();
        if (now < nextRefreshNanos) {
            return cachedLine;
        }
        nextRefreshNanos = now + REFRESH_NANOS;
        try {
            cachedLine = format(currentBytes());
        } catch (Throwable ignored) {
            cachedLine = null;
        }
        return cachedLine;
    }

    private static long currentBytes() {
        if (WINDOWS) {
            try {
                return WindowsProcessMemory.query();
            } catch (Throwable ignored) {
                return -1L;
            }
        }
        if (MAC) {
            try {
                return MacProcessMemory.query();
            } catch (Throwable ignored) {
                return -1L;
            }
        }
        if (LINUX) {
            try {
                return linuxBytes();
            } catch (Throwable ignored) {
                return -1L;
            }
        }
        return -1L;
    }

    /**
     * @return Resident set size plus swapped-out memory from /proc/self/status, or -1 when unreadable
     */
    private static long linuxBytes() {
        long rssKb = -1L;
        long swapKb = 0L;
        try {
            List<String> lines = Files.readAllLines(Path.of("/proc/self/status"));
            for (String line : lines) {
                if (line.startsWith("VmRSS:")) {
                    rssKb = parseKb(line);
                } else if (line.startsWith("VmSwap:")) {
                    long parsed = parseKb(line);
                    if (parsed > 0L) {
                        swapKb = parsed;
                    }
                }
            }
        } catch (Throwable ignored) {
            return -1L;
        }
        if (rssKb <= 0L) {
            return -1L;
        }
        return (rssKb + swapKb) * KILOBYTE;
    }

    private static long parseKb(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 2) {
            return -1L;
        }
        try {
            return Long.parseLong(parts[1]);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private static String format(long bytes) {
        if (bytes <= 0L) {
            return null;
        }
        long megabytes = bytes / MEGABYTE;
        return String.format(Locale.ROOT, "Total Mem: %d MB", megabytes);
    }
}
