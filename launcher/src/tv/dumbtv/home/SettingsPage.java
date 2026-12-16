package tv.dumbtv.home;

/**
 * Whether Amazon's standalone settings page (MainSettingsActivity) draws its first row above the
 * top of the screen, so the Settings chip should open {@link FireSettings}' list instead. Every
 * Fire OS 6 TV reported does (#77). On Fire OS 7 it follows the version of Amazon's home app,
 * com.amazon.tv.launcher, not the Fire OS build: 655016610, 723100110 and 724014210 cut the row
 * off, 728011210 and 732187410 draw it in full. Versions between 724014210 and 728011210 keep
 * Amazon's page until one is seen failing.
 */
final class SettingsPage {
    /** The newest com.amazon.tv.launcher versionCode seen cutting the row off on Fire OS 7. */
    static final int LAST_CUT_OFF = 724014210;

    private SettingsPage() {}

    /** @param amazonHome versionCode of com.amazon.tv.launcher, 0 if unknown */
    static boolean cutOff(int sdk, int amazonHome) {
        if (sdk < 26) return true;
        return sdk <= 28 && amazonHome > 0 && amazonHome <= LAST_CUT_OFF;
    }
}
