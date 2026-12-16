package tv.dumbtv.home;

/** Which TVs get the settings list because Amazon's settings page hides its first row. */
public final class SettingsPageTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) {
        check(SettingsPage.cutOff(25, 732187410), "Fire OS 6, whatever Amazon's home is");
        check(SettingsPage.cutOff(25, 0), "Fire OS 6 with the version unknown");
        check(SettingsPage.cutOff(28, 655016610), "Fire OS 7, PS7685");
        check(SettingsPage.cutOff(28, 723100110), "Fire OS 7, PS7704");
        check(SettingsPage.cutOff(28, 724014210), "Fire OS 7, PS7706");
        check(!SettingsPage.cutOff(28, 724014211), "Fire OS 7, newer than any seen failing");
        check(!SettingsPage.cutOff(28, 728011210), "Fire OS 7, PS7713 draws the row");
        check(!SettingsPage.cutOff(28, 732187410), "Fire OS 7, PS7717 draws the row");
        check(!SettingsPage.cutOff(28, 0), "Fire OS 7 with the version unknown keeps Amazon's page");
        check(!SettingsPage.cutOff(30, 724014210), "Fire OS 8 keeps Amazon's page");
        System.out.println("SettingsPageTest passed (Fire OS 6, 7 by Amazon home version, 8)");
    }
}
