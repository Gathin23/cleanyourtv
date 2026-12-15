package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public class RamBoostTest {

    private static final String LAUNCHER = "com.gathin.tvhome";
    private static final String YOUTUBE = "com.google.android.youtube.tv";
    private static final String MYTV = "vn.mytvnet.b2cott";

    @Test
    public void resultHoldsMetrics() {
        RamBoost.Result result = new RamBoost.Result(480L, 64L, 3);
        assertEquals(480L, result.afterFreeMb);
        assertEquals(64L, result.deltaMb);
        assertEquals(3, result.killedCount);
    }

    @Test
    public void boostTargetsSkipKeepPackageLauncherAndProtectedSystem() {
        List<String> all = RamBoost.boostTargets("", LAUNCHER);
        assertEquals(SingleAppPolicy.DEFAULT_HEAVY_MEDIA.size(), all.size());
        assertTrue(all.contains(MYTV));
        assertTrue(all.contains(YOUTUBE));
        for (String protectedPkg : SingleAppPolicy.PROTECTED_SYSTEM) {
            assertFalse(all.contains(protectedPkg));
        }

        List<String> keepingYouTube = RamBoost.boostTargets(YOUTUBE, LAUNCHER);
        assertFalse(keepingYouTube.contains(YOUTUBE));
        assertTrue(keepingYouTube.contains(MYTV));
        assertEquals(SingleAppPolicy.DEFAULT_HEAVY_MEDIA.size() - 1, keepingYouTube.size());
    }

    @Test
    public void computeKilledCountUsesVisibleProcessesOrFallsBackWhenRestricted() {
        List<String> targets = RamBoost.boostTargets("", LAUNCHER);

        // Restricted Android API >= 22 view: only launcher process is visible
        assertEquals(targets.size(), RamBoost.computeKilledCount(
                targets, Collections.singleton(LAUNCHER), LAUNCHER));
        assertEquals(targets.size(), RamBoost.computeKilledCount(
                targets, Collections.emptySet(), LAUNCHER));

        // Unfiltered process view: counts only matching running media targets
        Set<String> visibleMedia = new HashSet<>(Arrays.asList(LAUNCHER, MYTV, YOUTUBE, "com.android.settings"));
        assertEquals(2, RamBoost.computeKilledCount(targets, visibleMedia, LAUNCHER));

        Set<String> visibleNoMedia = new HashSet<>(Arrays.asList(LAUNCHER, "com.android.settings"));
        assertEquals(0, RamBoost.computeKilledCount(targets, visibleNoMedia, LAUNCHER));
    }

    @Test
    public void clearInternalCacheDeletesChildrenButPreservesRootDir() throws Exception {
        File root = Files.createTempDirectory("ram-boost-cache-test").toFile();
        try {
            File topFile = new File(root, "glide.bin");
            try (FileOutputStream out = new FileOutputStream(topFile)) {
                out.write(new byte[]{1, 2, 3, 4});
            }
            File nestedDir = new File(root, "image_cache/thumbs");
            assertTrue(nestedDir.mkdirs());
            File nestedFile = new File(nestedDir, "poster.webp");
            try (FileOutputStream out = new FileOutputStream(nestedFile)) {
                out.write(new byte[]{5, 6, 7});
            }

            assertTrue(RamBoost.clearInternalCache(root));
            assertTrue(root.exists());
            assertTrue(root.isDirectory());
            assertEquals(0, root.listFiles().length);
            assertFalse(topFile.exists());
            assertFalse(nestedDir.exists());
            assertFalse(nestedFile.exists());

            assertFalse(RamBoost.clearInternalCache(null));
            assertFalse(RamBoost.clearInternalCache(new File(root, "does-not-exist")));
        } finally {
            RamBoost.clearInternalCache(root);
            root.delete();
        }
    }
}
