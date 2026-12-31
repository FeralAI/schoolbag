package android.os;

/** What Poller asks of Android, on the desktop. */
public final class Process {
    public static final int THREAD_PRIORITY_BACKGROUND = 10;

    public static void setThreadPriority(int priority) { Thread.currentThread().setPriority(Thread.MIN_PRIORITY); }
}
