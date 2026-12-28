package tv.dumbtv.home;

public final class ClockVisibilityTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) {
        long builtAt = 1_798_000_000_000L;
        check(!ClockVisibility.show(builtAt - 1, builtAt),
                "hide the clock when the system time predates the build");
        check(!ClockVisibility.show(builtAt - 30L * 24 * 60 * 60 * 1000, builtAt),
                "keep the clock hidden while an offline system is still behind");
        check(ClockVisibility.show(builtAt, builtAt), "show the clock at the build time");
        check(ClockVisibility.show(builtAt + 1, builtAt), "show the clock after correction");
        check(!ClockVisibility.show(builtAt - 1, builtAt),
                "hide the clock again if the system time moves backwards");
        System.out.println("ClockVisibilityTest passed");
    }
}
