package tv.dumbtv.home;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;

/**
 * Art mode from the Art button, shown with Options › Art mode. Left/right change the painting,
 * any other key goes back to the home screen.
 */
public final class ArtScreen extends Activity {
    private ArtView art;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ArtView.translucent(getWindow());
        Config cfg = Config.get(this);
        cfg.refresh();
        art = new ArtView(this, Config.artEvery(cfg.get(Config.ART_EVERY), 5 * 60_000L));
        setContentView(art);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (ArtView.passesThrough(keyCode)) return super.onKeyDown(keyCode, event);
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) art.step(-1);
        else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) art.step(1);
        else finish();
        return true;
    }
}
