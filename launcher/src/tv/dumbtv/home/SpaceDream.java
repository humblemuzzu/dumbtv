package tv.dumbtv.home;

import android.service.dreams.DreamService;
import android.view.KeyEvent;

public final class SpaceDream extends DreamService {

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(true);
        setFullscreen(true);
        setContentView(new SpaceView(this));
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (ArtView.passesThrough(event.getKeyCode())) return super.dispatchKeyEvent(event);
        finish();
        return true;
    }
}
