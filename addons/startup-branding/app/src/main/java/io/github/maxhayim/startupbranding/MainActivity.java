package io.github.maxhayim.startupbranding;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;

/**
 * The tile and the card open this: every setting of the welcome screen, one row each. The picture, the
 * compatibility list and the reset have their own screens.
 */
public class MainActivity extends Activity {
    private Page page;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        page = new Page(this, getString(R.string.app_name), false);
        page.subtitle.setText(R.string.subtitle_main);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build(page.focused());
    }

    private void build(int focus) {
        page.rows.removeAllViews();
        Look l = Prefs.load(this);

        page.add(getString(R.string.welcome_screen), getString(R.string.welcome_screen_detail),
                () -> change(x -> x.mode = Look.next(Look.Mode.values(), x.mode)))
                .setValue(getString(Look.MODE_NAMES[l.mode.ordinal()]));
        page.add(getString(R.string.preview), getString(R.string.preview_detail),
                () -> startActivity(new Intent(this, WelcomeActivity.class).putExtra(WelcomeActivity.EXTRA_PREVIEW, true)));

        page.heading(getString(R.string.look));
        page.add(getString(R.string.custom_image), getString(R.string.custom_image_detail),
                () -> startActivity(new Intent(this, ImageActivity.class)))
                .setValue(l.image.isEmpty() ? getString(R.string.no_image) : l.image);
        page.add(getString(R.string.welcome_text), getString(R.string.welcome_text_detail, Look.MAX_TEXT),
                () -> page.ask(getString(R.string.welcome_text_dialog), l.text, Look.MAX_TEXT, s -> change(x -> x.text = Look.clean(s, Look.MAX_TEXT))))
                .setValue(l.text.isEmpty() ? getString(R.string.none) : l.text);
        page.add(getString(R.string.text_position), getString(R.string.text_position_detail),
                () -> change(x -> x.place = Look.next(Look.Place.values(), x.place)))
                .setValue(getString(Look.PLACE_NAMES[l.place.ordinal()]));
        page.add(getString(R.string.background_color), getString(R.string.background_color_detail),
                () -> change(x -> x.color = (x.color + 1) % Look.COLORS.length))
                .setValue(getString(Look.COLOR_NAMES[l.color]));
        page.add(getString(R.string.duration), getString(R.string.duration_detail),
                () -> change(x -> x.seconds = Look.nextDuration(x.seconds)))
                .setValue(getString(Look.durationName(l.seconds), l.seconds));

        page.heading(getString(R.string.names));
        String system = Settings.Global.getString(getContentResolver(), Settings.Global.DEVICE_NAME);
        page.add(getString(R.string.device_name), getString(R.string.device_name_detail),
                this::openDeviceName)
                .setValue(system == null ? getString(R.string.unknown) : system);
        page.add(getString(R.string.nickname), getString(R.string.nickname_detail),
                () -> page.ask(getString(R.string.nickname_dialog), l.nickname, Look.MAX_NICKNAME,
                        s -> change(x -> x.nickname = Look.clean(s, Look.MAX_NICKNAME))))
                .setValue(l.nickname.isEmpty() ? getString(R.string.none) : l.nickname);

        page.heading(getString(R.string.more));
        page.add(getString(R.string.compatibility), getString(R.string.compatibility_detail),
                () -> startActivity(new Intent(this, CompatActivity.class)));
        page.add(getString(R.string.restore_defaults), getString(R.string.restore_defaults_detail),
                () -> startActivity(new Intent(this, ResetActivity.class)));
        page.focus(focus);
    }

    private interface Change {
        void apply(Look l);
    }

    private void change(Change c) {
        Look l = Prefs.load(this);
        c.apply(l);
        Prefs.save(this, l);
        build(page.focused());
    }

    private void openDeviceName() {
        for (Intent i : DeviceInfo.nameSettings()) {
            try {
                startActivity(i);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // The next, more general screen.
            }
        }
        page.subtitle.setText(R.string.no_name_settings);
    }
}
