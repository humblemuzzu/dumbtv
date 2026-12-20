package tv.dumbtv.home;

public final class ScreenHoldTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static final class Window implements ScreenHold.Host {
        long now, due;
        Runnable task;
        boolean held;

        public long uptime() { return now; }
        public void postAt(Runnable r, long at) {
            check(task == null, "duplicate expiry");
            task = r;
            due = at;
        }
        public void cancel(Runnable r) {
            check(task == r, "wrong expiry cancelled");
            task = null;
        }
        public void keepOn(boolean on) {
            check(held != on, "redundant flag update");
            held = on;
        }
        void fire() {
            now = due;
            Runnable r = task;
            task = null;
            r.run();
        }
    }

    public static void main(String[] args) {
        Window w = new Window();
        ScreenHold h = new ScreenHold(w);
        h.resume("default");
        h.interact();
        check(!w.held && w.task == null, "default respects system policy");
        h.resume("5");
        check(w.held && w.task != null && w.due == 300_000, "start on resume");
        w.now = 299_999;
        h.interact();
        h.interact();
        check(w.due == 300_000, "input does not churn queue");
        w.fire();
        check(w.held && w.task != null && w.due == 599_999, "latest input wins");
        w.fire();
        check(!w.held && w.task == null, "expiry releases and stops");
        h.interact();
        check(w.held && w.task != null && w.due == 899_999, "input after expiry re-arms");
        h.pause();
        h.interact();
        check(!w.held && w.task == null, "no hold or callback while paused");
        h.resume("180");
        check(w.held && w.task != null && w.due == w.now + 10_800_000L, "new resume uses new duration");
        h.pause();
        h.resume("always");
        h.interact();
        check(w.held && w.task == null, "always has no expiry");
        h.pause();
        check(!w.held, "always only while resumed");
        System.out.println("ScreenHoldTest passed");
    }
}
