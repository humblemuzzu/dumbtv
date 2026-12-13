package tv.dumbtv.home;

/** Resumed Home's window flag and inactivity deadline. All calls run on the UI thread. */
final class ScreenHold {
    interface Host {
        long uptime();
        void postAt(Runnable task, long uptime);
        void cancel(Runnable task);
        void keepOn(boolean on);
    }

    private final Host host;
    private final Runnable expiry = this::expire;
    private long duration, deadline;
    private boolean pending, held;

    ScreenHold(Host host) {
        this.host = host;
    }

    /** The choice has already been validated by Config. */
    void resume(String choice) {
        pause();
        if ("always".equals(choice)) {
            hold(true);
        } else if (!"default".equals(choice)) {
            duration = Integer.parseInt(choice) * 60_000L;
            interact();
        }
    }

    void interact() {
        if (duration == 0) return;
        deadline = host.uptime() + duration;
        hold(true);
        if (!pending) {
            pending = true;
            host.postAt(expiry, deadline);
        }
    }

    private void expire() {
        if (!pending) return;
        if (host.uptime() < deadline) {
            // Input moved the deadline. No need to churn the queue on every key repeat.
            host.postAt(expiry, deadline);
        } else {
            pending = false;
            hold(false);
        }
    }

    void pause() {
        if (pending) host.cancel(expiry);
        pending = false;
        duration = 0;
        hold(false);
    }

    private void hold(boolean on) {
        if (held == on) return;
        held = on;
        host.keepOn(on);
    }
}
