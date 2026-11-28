package io.github.kondus00.tonal;

/**
 * For a remote button held down (the launcher's "hold:" entry in app_keys): switches the effects off, so the TV
 * plays its own sound, and on again, and says which for a moment over whatever plays.
 */
public class PowerActivity extends CycleActivity {

    @Override
    protected String[] step(SoundEngine e) {
        boolean on = !e.enabled();
        e.setEnabled(on);
        return new String[]{getString(R.string.app_name), getString(on ? R.string.effects_on : R.string.effects_off)};
    }
}
