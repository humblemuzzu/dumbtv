package tv.dumbtv.home;

// Fire OS 6 always cuts MainSettingsActivity's top row (#77); on Fire OS 7 it tracks launcher versionCode.
final class SettingsPage {
    static final int LAST_CUT_OFF = 724014210;

    private SettingsPage() {}

    static boolean cutOff(int sdk, int amazonHome) {
        if (sdk < 26) return true;
        return sdk <= 28 && amazonHome > 0 && amazonHome <= LAST_CUT_OFF;
    }
}
