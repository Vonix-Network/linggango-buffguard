package net.vonix.linggangobuffguard;

import java.io.IOException;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Dumps every thread's stack if the server does not finish starting within a
 * bounded time.
 *
 * <p>A stalled {@code prepareLevels} loop produces no exception, so the only
 * evidence it leaves is a frozen log. This watchdog runs on its own daemon
 * thread, waits for the server-started signal, and on timeout writes a full
 * {@link ThreadMXBean} dump with monitors and synchronisers to
 * {@code logs/} plus one summary line to the server log.
 *
 * <p>It never cancels startup and never exits the JVM: it is diagnostic only.
 */
public final class StartupHangWatchdog implements Runnable {

    private static final Logger LOGGER = LogManager.getLogger("linggangobuffguard");
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss", Locale.ROOT).withZone(ZoneId.systemDefault());

    private static volatile boolean serverStarted;
    private static volatile long startedAtNanos = System.nanoTime();
    private static volatile long timeoutSeconds = 240L;
    private static volatile boolean dumped;

    private StartupHangWatchdog() {
    }

    /** Arms the watchdog. Safe to call more than once. */
    public static void arm(final long seconds) {
        timeoutSeconds = Math.max(30L, seconds);
        startedAtNanos = System.nanoTime();
        Thread thread = new Thread(new StartupHangWatchdog(), "LinggangoBuffGuard-Watchdog");
        thread.setDaemon(true);
        thread.start();
    }

    /** Records that the server reached the started state, disarming the dump. */
    public static void markServerStarted() {
        serverStarted = true;
    }

    /** True once the server has reported itself started. */
    public static boolean hasServerStarted() {
        return serverStarted;
    }

    @Override
    public void run() {
        while (!serverStarted) {
            long elapsedSeconds = (System.nanoTime() - startedAtNanos) / 1_000_000_000L;
            if (elapsedSeconds >= timeoutSeconds) {
                dumpOnce("startup exceeded " + timeoutSeconds + "s");
                return;
            }
            try {
                Thread.sleep(2_000L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private static synchronized void dumpOnce(final String reason) {
        if (dumped) {
            return;
        }
        dumped = true;

        String text = buildDump(reason);
        String stamp = STAMP.format(Instant.now());
        Path target = Paths.get("logs", "linggango-hang-" + stamp + ".txt");
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, text.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            LOGGER.error("[LinggangoBuffGuard] server did not start within {}s ({}); thread dump written to {}",
                    timeoutSeconds, reason, target.toAbsolutePath());
        } catch (IOException ioFailure) {
            LOGGER.error("[LinggangoBuffGuard] could not write hang dump to {}: {}",
                    target.toAbsolutePath(), ioFailure.toString());
        }

        // Also put it in the live log so a panel-tail of latest.log shows the stall.
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] ids = bean.getAllThreadIds();
        for (ThreadInfo info : bean.getThreadInfo(ids, true, true)) {
            if (info == null) {
                continue;
            }
            if (!"Server thread".equals(info.getThreadName())
                    && info.getThreadState() != Thread.State.BLOCKED
                    && info.getThreadState() != Thread.State.WAITING) {
                continue;
            }
            LOGGER.error("[LinggangoBuffGuard] {} {} {}", info.getThreadName(), info.getThreadState(),
                    firstFrame(info));
        }
    }

    private static String firstFrame(final ThreadInfo info) {
        StackTraceElement[] frames = info.getStackTrace();
        return frames.length == 0 ? "<no frames>" : frames[0].toString();
    }

    private static String buildDump(final String reason) {
        StringBuilder out = new StringBuilder(64 * 1024);
        out.append("LinggangoBuffGuard startup hang dump\n")
                .append("time=").append(Instant.now()).append('\n')
                .append("reason=").append(reason).append('\n')
                .append("java=").append(System.getProperty("java.version"))
                .append(" vm=").append(System.getProperty("java.vm.name")).append('\n')
                .append("os=").append(System.getProperty("os.name")).append(' ')
                .append(System.getProperty("os.version")).append(' ')
                .append(System.getProperty("os.arch")).append('\n')
                .append("heap=used=").append(usedHeapMb()).append("MiB max=")
                .append(Runtime.getRuntime().maxMemory() / (1024L * 1024L)).append("MiB\n\n");

        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] ids = bean.getAllThreadIds();
        ThreadInfo[] infos = bean.getThreadInfo(ids, true, true);
        for (ThreadInfo info : infos) {
            if (info == null) {
                continue;
            }
            out.append('"').append(info.getThreadName()).append("\" id=").append(info.getThreadId())
                    .append(" state=").append(info.getThreadState());
            if (info.getLockName() != null) {
                out.append(" waiting-on=").append(info.getLockName());
            }
            if (info.getLockOwnerName() != null) {
                out.append(" owner=\"").append(info.getLockOwnerName())
                        .append("\" id=").append(info.getLockOwnerId());
            }
            out.append('\n');
            for (StackTraceElement frame : info.getStackTrace()) {
                out.append("    at ").append(frame).append('\n');
            }
            for (MonitorInfo monitor : info.getLockedMonitors()) {
                out.append("    locked ").append(monitor).append('\n');
            }
            for (LockInfo lock : info.getLockedSynchronizers()) {
                out.append("    holds ").append(lock).append('\n');
            }
            out.append('\n');
        }

        long[] deadlocked = bean.findDeadlockedThreads();
        out.append("deadlocked threads: ");
        if (deadlocked == null || deadlocked.length == 0) {
            out.append("none\n");
        } else {
            for (long id : deadlocked) {
                out.append(id).append(' ');
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
    }
}
