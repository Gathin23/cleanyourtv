package io.github.magicdude4eva.cuckooclock;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;

/** Shows the scene until Back. Right jumps ahead to the next thing worth seeing; OK switches the sound. */
public class PreviewActivity extends Activity {

    private SceneView view;
    private Toast toast;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new SceneView(this, new CuckooClockScene(this));
        setContentView(view);
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent event) {
        if (key == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (event.getRepeatCount() == 0) {
                view.skip();
                if (!Sound.on(this)) say(Scene.local("The sound is off. Press OK to switch it on.", "Der Ton ist aus. Mit OK einschalten.",
                        "O som está desligado. Pressione OK para ligar."));
            }
            return true;
        }
        if (event.getRepeatCount() == 0 && (key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER)) {
            say(Sound.toggle(this) ? Scene.local("Sound on, from 8:00 to 22:00", "Ton an, von 8:00 bis 22:00", "Som ligado, das 8:00 às 22:00") : Scene.local("Sound off", "Ton aus", "Som desligado"));
            return true;
        }
        return super.onKeyDown(key, event);
    }

    private void say(String text) {
        if (toast != null) toast.cancel();
        toast = Toast.makeText(this, text, Toast.LENGTH_SHORT);
        toast.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.start();
    }

    @Override
    protected void onPause() {
        view.stop();
        super.onPause();
    }
}
