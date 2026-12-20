package tv.dumbtv.home;

import java.util.Arrays;
import java.util.List;

/** Host-side checks for Art mode's art.txt and its Options switch, without a device. */
public final class ArtTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) {
        List<String[]> works = ArtView.parse(Arrays.asList(
                "# file\ttitle\tartist\tdate",
                "",
                "01-wave.jpg\tThe Great Wave\tHokusai\tc. 1831",
                "  02-bare.png  ",
                "03-two.jpg\tTitle only",
                "../outside.jpg\tEscapes art/",
                "sub/inside.jpg\tA folder",
                "back\\slash.jpg\tA Windows path",
                ".hidden.jpg\tA dot file",
                "\tNo file"));
        check(works.size() == 3, "comments, blanks and unsafe names skipped, three kept");
        check("01-wave.jpg".equals(works.get(0)[0]), "file name first");
        check("The Great Wave".equals(works.get(0)[1]) && "Hokusai".equals(works.get(0)[2])
                && "c. 1831".equals(works.get(0)[3]), "title, artist, date");
        check("02-bare.png".equals(works.get(1)[0]) && works.get(1).length == 1, "a bare picture, trimmed");
        check(works.get(2).length == 2 && "Title only".equals(works.get(2)[1]), "missing fields allowed");

        check(ArtView.passesThrough(android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
                && ArtView.passesThrough(android.view.KeyEvent.KEYCODE_VOLUME_MUTE)
                && !ArtView.passesThrough(android.view.KeyEvent.KEYCODE_BACK)
                && !ArtView.passesThrough(android.view.KeyEvent.KEYCODE_DPAD_RIGHT), "volume keys reach the system");
        check("off".equals(Config.ART.fallback), "Art mode is off until turned on");
        check(Arrays.asList(Config.CHOICES).contains(Config.ART), "Art mode shows in Options");
        check("off".equals(Config.ART_CLOCK.fallback), "the Art mode clock is off until turned on");
        check(Arrays.asList(Config.ART_CLOCK.values).equals(Arrays.asList("off", "on", "date")),
                "art_clock=off|on|date");
        List<Config.Choice> choices = Arrays.asList(Config.CHOICES);
        check(choices.indexOf(Config.ART_CLOCK) == choices.indexOf(Config.ART) + 1,
                "the Art mode clock sits under Art mode in Options");
        check(Config.hours24("24h", false) && !Config.hours24("12h", true), "24-hour and 12-hour as chosen");
        check(Config.hours24("auto", true) && !Config.hours24("auto", false), "System follows the TV");
        check("auto".equals(Config.ART_EVERY.fallback), "the picture interval is automatic until changed");
        check(choices.contains(Config.ART_EVERY), "the picture interval shows in Options");
        check(Config.artEvery("auto", 180_000L) == 180_000L && Config.artEvery("auto", 300_000L) == 300_000L,
                "Automatic keeps three minutes as the screensaver and five from the Art button");
        check(Config.artEvery("1", 180_000L) == 60_000L && Config.artEvery("30", 300_000L) == 1_800_000L,
                "minutes as chosen");
        check(Config.artEvery("0", 180_000L) == 180_000L && Config.artEvery("soon", 300_000L) == 300_000L,
                "nothing below a minute, and a bad value falls back");
        System.out.println("ArtTest passed");
    }
}
