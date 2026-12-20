package tv.dumbtv.home;

/** The mode picker must round-trip existing home.conf values, including the two adaptive modes. */
public final class BackgroundModesTest {
    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    public static void main(String[] args) {
        String color = "black";
        for (String expected : new String[] {"graphite", "midnight", "adaptive", "black"}) {
            equal(BackgroundModes.Mode.COLOR, BackgroundModes.of(color));
            color = BackgroundModes.stepVariant(color, 1);
            equal(expected, color);
        }
        equal("adaptive", BackgroundModes.stepVariant("black", -1));
        equal("adaptive-tint", BackgroundModes.stepVariant("image", -1));
        equal("image", BackgroundModes.stepVariant("adaptive-tint", 1));

        BackgroundModes modes = new BackgroundModes();
        equal("image", modes.stepMode("midnight", 1));
        equal("video", modes.stepMode("adaptive-tint", 1));
        equal("aurora", modes.stepMode("video", 1));
        equal("midnight", modes.stepMode("aurora", 1));
        equal("adaptive-tint", modes.stepMode("midnight", 1));
        equal("aurora", new BackgroundModes().stepMode("black", -1));
        System.out.println("BackgroundModesTest passed");
    }
}
