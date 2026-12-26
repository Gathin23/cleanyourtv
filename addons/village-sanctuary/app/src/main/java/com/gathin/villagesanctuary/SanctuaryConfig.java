package com.gathin.villagesanctuary;

/**
 * Easy-to-edit configuration constants for Village Sanctuary.
 * Update LATITUDE, LONGITUDE, and LOCATION_NAME to switch cities (e.g., Kanpur vs Noida).
 */
public final class SanctuaryConfig {
    private SanctuaryConfig() { }

    // Default location: Kanpur, India (Noida, India: 28.5355, 77.3910)
    public static final String LOCATION_NAME = "Kanpur, IN";
    public static final double LATITUDE = 26.4499;
    public static final double LONGITUDE = 80.3319;

    // 16:9 offscreen pixel buffer (scales exactly 4x to 720p and 6x to 1080p)
    public static final int PIXEL_WIDTH = 320;
    public static final int PIXEL_HEIGHT = 180;

    // Performance and timing budgets for low-RAM TVs (Mi TV 4A / Mali-450)
    public static final int TARGET_FPS = 30;
    public static final long POLL_INTERVAL_MS = 35L * 60_000L;
    public static final long RETRY_INTERVAL_MS = 5L * 60_000L;
    public static final int HTTP_TIMEOUT_MS = 8_000;
    public static final long PREVIEW_TIMEOUT_MS = 30_000L;
}
