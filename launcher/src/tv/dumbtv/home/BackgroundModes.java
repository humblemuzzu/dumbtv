package tv.dumbtv.home;

import java.util.Arrays;

/** Options groups the existing background values; home.conf still stores only one of them. */
final class BackgroundModes {
    enum Mode {
        COLOR("black", "graphite", "midnight", "adaptive"),
        IMAGE("image", "adaptive-tint"),
        VIDEO("video"),
        AURORA("aurora");

        private final String[] variants;
        Mode(String... variants) { this.variants = variants; }
    }

    private final String[] remembered = new String[Mode.values().length];

    static Mode of(String value) {
        for (Mode m : Mode.values()) {
            if (Arrays.asList(m.variants).contains(value)) return m;
        }
        return Mode.COLOR;
    }

    String stepMode(String current, int by) {
        Mode from = of(current);
        remembered[from.ordinal()] = current;
        Mode[] modes = Mode.values();
        Mode to = modes[(from.ordinal() + by + modes.length) % modes.length];
        String last = remembered[to.ordinal()];
        return last == null ? to.variants[0] : last;
    }

    static String stepVariant(String current, int by) {
        String[] variants = of(current).variants;
        int i = Arrays.asList(variants).indexOf(current);
        return variants[(i + by + variants.length) % variants.length];
    }
}
