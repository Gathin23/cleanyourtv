package com.gathin.tvhome;

import android.content.pm.PackageManager;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class BootHomeActivityTest {
    @Test public void onMeansEnabled() {
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, BootHomeActivity.enabledSetting(true));
    }

    @Test public void offMeansDefaultManifestDisabled() {
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, BootHomeActivity.enabledSetting(false));
    }
}
