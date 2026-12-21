package tv.dumbtv.home;

final class ClockVisibility {
    static boolean show(long now, long builtAt) {
        return now >= builtAt;
    }
}
