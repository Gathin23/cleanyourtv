package com.gathin.hindipanchang;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Classic Hindi Panchang TV UI:
 * - Centered compact Gregorian + Hindu header scrim over vivid seasonal artwork
 * - Top-right controls: Location pill, Today pill, and circular Gear icon button
 * - Centered 3D moon-orb calendar grid flanked by ‹ › month chevrons
 * - Bottom 3 circular IconTileView dock orbs: सुविचार, पंचांग, व्रत/पर्व
 * - Compact centered frosted-glass Panchang modal with 12h Solar Arc, 6 cards,
 *   meaningful insight bar, and on-demand Extras toggle for Brahma/Vijay/Choghadiya.
 */
final class PanchangPanel extends FrameLayout {

    private static final int HORIZONTAL = LinearLayout.HORIZONTAL;
    private static final int VERTICAL = LinearLayout.VERTICAL;

    private static final int MODAL_NONE = 0;
    private static final int MODAL_WISDOM = 1;
    private static final int MODAL_PANCHANG = 2;
    private static final int MODAL_VRAT = 3;

    private static final int TEXT_IVORY = 0xFFFFFBF2;
    private static final int TEXT_SOFT = 0xFFEAE2D0;
    private static final int TEXT_DIM = 0xFFC2B59E;
    private static final int GOLD_WARM = 0xFFFDE68A;
    private static final int GOLD_BRIGHT = 0xFFFBBF24;
    private static final int ACCENT_AMBER = 0xFFF59E0B;
    private static final int GREEN_GOOD = 0xFF34D399;
    private static final int RED_RAHU = 0xFFF87171;

    private static final DateTimeFormatter SHORT_FEST_DATE_FMT =
            DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    interface HostCallbacks {
        void onPickCityRequested();
        void onOpenSettingsRequested();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService monthCalcExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "PanchangMonthCalc");
        t.setDaemon(true);
        return t;
    });
    private final AtomicInteger renderGeneration = new AtomicInteger(0);
    private final boolean dream;
    private HostCallbacks callbacks;

    private LocationStore.Place place;
    private int monthOffset = 0;
    private LocalDate selectedDate;
    private LocalDate shownToday;
    private int wisdomDayOfYear;
    private int simMinutes = 810;
    private boolean isLiveSim = true;
    private int activeModal = MODAL_NONE;
    private int focusedLimbIndex = 0;
    private View lastHomeFocus;

    // Layers
    private SacredBackdropView backdropView;
    private FrameLayout homeLayer;
    private FrameLayout wisdomFullScreenLayer;
    private FrameLayout modalOverlayLayer;

    // Home views
    private TextView btnLocationChip;
    private TextView btnTodayPin;
    private CircleIconButtonView btnSettingsGear;
    private TextView topGregorianDate;
    private TextView topHinduSubtitle;
    private TextView calMonthLabel;
    private CircleIconButtonView btnLeftChevron;
    private CircleIconButtonView btnRightChevron;
    private final LunarDayCellView[] moonCells = new LunarDayCellView[42];
    private final TextView[] wkHeaders = new TextView[7];
    private LinearLayout weekRow6;
    private final IconTileView[] squareTiles = new IconTileView[3];

    private int langMode;
    private int textSizeLevel;
    private boolean showExtras;

    // Full-Screen Sacred Manuscript (सुविचार)
    private TextView wisSource;
    private TextView wisSanskrit;
    private TextView wisHindi;
    private TextView wisEnglish;
    private CircleIconButtonView wisShuffleBtn;
    private CircleIconButtonView wisCloseBtn;

    // Compact Panchang Modal (Modal 2)
    private LinearLayout panchangCard;
    private TextView panDateTitle;
    private TextView panSunMoonBadges;
    private TextView btnExtrasToggle;
    private CircleIconButtonView panCloseBtn;
    private SolarArcView solarArcView;
    private final LinearLayout[] limbPills = new LinearLayout[6];
    private final TextView[] limbRowLabels = new TextView[6];
    private final TextView[] limbRowMain = new TextView[6];
    private final TextView[] limbRowSub = new TextView[6];
    private TextView limbInsightBar;
    private TextView extrasDetailBar;

    // Vrat & Festival Modal (Modal 3)
    private LinearLayout vratCard;
    private TextView vratDateHeader;
    private TextView vratMainTitle;
    private TextView vratRuleBody;
    private TextView vratMoonBadge;
    private TextView vratUpcomingHeader;
    private final LinearLayout[] upcomingPills = new LinearLayout[4];
    private final TextView[] upcomingTitles = new TextView[4];
    private final TextView[] upcomingDates = new TextView[4];
    private final List<LocalDate> upcomingFestDates = new ArrayList<>();
    private CircleIconButtonView vratCloseBtn;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            ZonedDateTime now = ZonedDateTime.now(place.zoneId());
            if (followDateChange()) rebuildCalendarAndHeader();
            if (isLiveSim) {
                simMinutes = now.getHour() * 60 + now.getMinute();
                if (activeModal == MODAL_PANCHANG) refreshActiveModal();
            }
            handler.postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L);
        }
    };

    /** The day to show once the local date moves from lastToday to today: today when the screen was on lastToday's month and day. */
    static LocalDate dayAfterDateChange(LocalDate selected, LocalDate lastToday, LocalDate today, int monthOffset) {
        if (monthOffset == 0 && selected.equals(lastToday) && !today.equals(lastToday)) return today;
        return selected;
    }

    /** The month offset that keeps the same calendar month on screen once the local date moves from lastToday to today. */
    static int monthOffsetAfterDateChange(int monthOffset, LocalDate lastToday, LocalDate today, boolean followsToday) {
        if (followsToday) return 0;
        YearMonth shown = YearMonth.from(lastToday).plusMonths(monthOffset);
        return (int) ChronoUnit.MONTHS.between(YearMonth.from(today), shown);
    }

    /** Formats city chip as City · TZ without repeating the city name when zone names match. */
    static String formatLocationChipText(LocationStore.Place place, LocalDate date, int langMode) {
        ZonedDateTime zdt = date.atTime(12, 0).atZone(place.zoneId());
        String tzShort = DateTimeFormatter.ofPattern("zzz", Locale.ENGLISH).format(zdt);
        if (tzShort.equalsIgnoreCase(place.name)) {
            String off = zdt.getOffset().getId();
            tzShort = "Z".equals(off) ? "UTC" : ("UTC" + off);
        }
        return "◉ " + place.name + " · " + tzShort;
    }

    /** Returns meaning and traditional guidance for the focused card (0..5). */
    static String explainLimb(PanchangEngine.DayPanchang dp, int idx, int langMode) {
        boolean enOnly = langMode == LocationStore.LANG_ENGLISH;
        switch (idx) {
            case 0:
                if (dp.tithiSpanNote != null && !dp.tithiSpanNote.isEmpty()) {
                    return enOnly
                            ? ("Tithi: " + dp.tithiSpanNote + " — verify fasts against sunrise rules.")
                            : ("तिथि विचार: " + dp.tithiSpanNote + " — व्रत व शुभ कार्य सूर्योदय तिथि से तय होते हैं।");
                }
                return dp.isShuklaPaksha
                        ? (enOnly ? "Tithi: Shukla Paksha waxing phase favors growth, new beginnings, and prayers."
                                  : "तिथि विचार: शुक्ल पक्ष (बढ़ता चन्द्र) नए आरंभ व शुभ कार्यों के लिए अनुकूल है।")
                        : (enOnly ? "Tithi: Krishna Paksha waning phase favors completion, reflection, and discipline."
                                  : "तिथि विचार: कृष्ण पक्ष (घटता चन्द्र) कार्यों के समापन व साधना के लिए उपयुक्त है।");
            case 1:
                return enOnly
                        ? ("Vara & Rashi: Moon transits " + dp.moonRashiEn + " while Sun is in " + dp.sunRashiEn + ".")
                        : ("वार एवं राशि: आज चन्द्रमा " + dp.moonRashiHi + " व सूर्य " + dp.sunRashiHi + " राशि में हैं।");
            case 2:
                if (dp.hasGandmool) {
                    return enOnly
                            ? "Nakshatra: Gandmool active — traditionally avoid major new starts; prayer is auspicious."
                            : "नक्षत्र विचार: गण्डमूल नक्षत्र में बड़े मांगलिक आरंभ टालने की परंपरा है।";
                }
                if (dp.hasPanchak) {
                    return enOnly
                            ? "Nakshatra: Panchak active — folklore advises deferring wood/roof work and south travel."
                            : "नक्षत्र विचार: पंचक काल में काष्ठ संग्रह, छत निर्माण व दक्षिण यात्रा टालने का विधान है।";
                }
                return enOnly
                        ? ("Nakshatra: " + dp.nakshatraEn + " supports steady daily work till " + dp.nakshatraEndFormatted + ".")
                        : ("नक्षत्र विचार: " + dp.nakshatraHi + " नक्षत्र नित्य कर्मों व शुभ संकल्पों के लिए अनुकूल है।");
            case 3:
                int yi = dp.yogaIndex;
                boolean caution = (yi == 0 || yi == 5 || yi == 8 || yi == 9 || yi == 14 || yi == 16 || yi == 18 || yi == 26);
                if (caution) {
                    return enOnly
                            ? ("Yoga: " + dp.yogaEn + " is cautionary — complete ongoing tasks before major starts.")
                            : ("योग विचार: " + dp.yogaHi + " योग को सामान्यतः वर्जित माना जाता है; चलते कार्य पूरे करें।");
                }
                return enOnly
                        ? ("Yoga: " + dp.yogaEn + " harmonizes Sun & Moon longitudes for constructive work.")
                        : ("योग विचार: " + dp.yogaHi + " सूर्य-चन्द्र का शुभ योग है।");
            case 4:
                if (dp.hasBhadra) {
                    return enOnly
                            ? "Karana: Bhadra (Vishti) active — avoid auspicious commencements until " + dp.karanaEndFormatted + "."
                            : "करण विचार: भद्रा (विष्टि) सक्रिय है — समाप्ति (" + dp.karanaEndFormatted + ") तक शुभ आरंभ टालें।";
                }
                return enOnly
                        ? ("Karana: " + dp.karanaEn + " supports regular daily activity (" + dp.bhadraNoteEn + ").")
                        : ("करण विचार: " + dp.karanaHi + " दैनिक कार्यों के लिए उपयुक्त है (" + dp.bhadraNoteHi + ")।");
            case 5:
            default:
                if (dp.sunState != PanchangEngine.SUN_NORMAL) {
                    return enOnly
                            ? "Muhurat: Polar day/night — solar sunrise-to-sunset Muhurta windows are unavailable."
                            : "मुहूर्त: ध्रुवीय दिन/रात्रि में सामान्य सूर्योदय-सूर्यास्त मुहूर्त उपलब्ध नहीं हैं।";
                }
                return enOnly
                        ? "Abhijit is the midday auspicious window; Rahu Kaal (1/8th day) is avoided for new starts."
                        : "अभिजीत मध्याह्न शुभ मुहूर्त है; राहुकाल में नया आरंभ, यात्रा व मांगलिक कार्य टाले जाते हैं।";
        }
    }

    private boolean followDateChange() {
        LocalDate today = LocalDate.now(place.zoneId());
        if (today.equals(shownToday)) return false;
        LocalDate next = dayAfterDateChange(selectedDate, shownToday, today, monthOffset);
        boolean follows = !next.equals(selectedDate);
        monthOffset = monthOffsetAfterDateChange(monthOffset, shownToday, today, follows);
        if (follows) {
            if (wisdomDayOfYear == selectedDate.getDayOfYear()) wisdomDayOfYear = next.getDayOfYear();
            selectedDate = next;
        }
        shownToday = today;
        return true;
    }

    PanchangPanel(Context context, boolean dream) {
        super(context);
        this.dream = dream;
        this.place = LocationStore.load(context);
        this.langMode = LocationStore.getLang(context);
        this.textSizeLevel = LocationStore.getTextSizeLevel(context);
        ZonedDateTime now = ZonedDateTime.now(place.zoneId());
        this.selectedDate = now.toLocalDate();
        this.shownToday = selectedDate;
        this.wisdomDayOfYear = selectedDate.getDayOfYear();
        this.simMinutes = now.getHour() * 60 + now.getMinute();

        setClipChildren(false);
        setClipToPadding(false);

        backdropView = new SacredBackdropView(context, false);
        backdropView.setBackdropStyle(LocationStore.getBackdropStyle(context));
        addView(backdropView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        homeLayer = buildMinimalHomeLayer(context);
        addView(homeLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        if (!dream) {
            wisdomFullScreenLayer = buildFullScreenWisdomLayer(context);
            wisdomFullScreenLayer.setVisibility(View.GONE);
            wisdomFullScreenLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            addView(wisdomFullScreenLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            modalOverlayLayer = buildModalOverlayLayer(context);
            modalOverlayLayer.setVisibility(View.GONE);
            modalOverlayLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            addView(modalOverlayLayer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }
        applyTextScale();
    }

    void setHostCallbacks(HostCallbacks cb) {
        this.callbacks = cb;
    }

    void updatePlace(LocationStore.Place newPlace) {
        this.place = newPlace;
        followDateChange();
        rebuildCalendarAndHeader();
    }

    void reloadSettings() {
        this.langMode = LocationStore.getLang(getContext());
        this.textSizeLevel = LocationStore.getTextSizeLevel(getContext());
        if (backdropView != null) {
            backdropView.setBackdropStyle(LocationStore.getBackdropStyle(getContext()));
        }
        applyTextScale();
        applyLanguageMode();
    }

    boolean handleBackPress() {
        if (activeModal != MODAL_NONE) {
            closeModal();
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // 1. CLASSIC CENTERED HOME LAYER
    // -------------------------------------------------------------------------
    private FrameLayout buildMinimalHomeLayer(Context context) {
        FrameLayout layer = new FrameLayout(context);
        layer.setClipChildren(false);
        layer.setClipToPadding(false);
        layer.setPadding(dp(36), dp(20), dp(36), dp(18));

        // Top-Right Corner: City · TZ pill + Today pill + Gear icon button
        if (!dream) {
            LinearLayout topRight = new LinearLayout(context);
            topRight.setOrientation(HORIZONTAL);
            topRight.setGravity(Gravity.CENTER_VERTICAL);
            topRight.setClipChildren(false);
            topRight.setClipToPadding(false);

            btnLocationChip = makePillButton(formatLocationChipText(place, selectedDate, langMode), v -> {
                if (callbacks != null) callbacks.onPickCityRequested();
            });
            btnLocationChip.setId(View.generateViewId());
            btnLocationChip.setSingleLine(true);
            btnLocationChip.setEllipsize(TextUtils.TruncateAt.END);

            btnTodayPin = makePillButton(todayPillLabel(), v -> jumpToToday());
            btnTodayPin.setId(View.generateViewId());
            btnTodayPin.setContentDescription("Jump to Today");

            btnSettingsGear = new CircleIconButtonView(context, CircleIconButtonView.TYPE_SETTINGS, v -> {
                if (callbacks != null) callbacks.onOpenSettingsRequested();
            });
            btnSettingsGear.setId(View.generateViewId());

            topRight.addView(btnLocationChip);
            addSpacer(topRight, 8, 1);
            topRight.addView(btnTodayPin);
            addSpacer(topRight, 8, 1);
            topRight.addView(btnSettingsGear, new LinearLayout.LayoutParams(dp(36), dp(36)));

            layer.addView(topRight, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END));
        }

        // Center Column: Compact Centered Header Scrim + [‹ Calendar ›] + 3 Circular Dock Orbs
        LinearLayout centerCol = new LinearLayout(context);
        centerCol.setOrientation(VERTICAL);
        centerCol.setGravity(Gravity.CENTER_HORIZONTAL);
        centerCol.setClipChildren(false);
        centerCol.setClipToPadding(false);

        LinearLayout headerScrim = new LinearLayout(context);
        headerScrim.setOrientation(VERTICAL);
        headerScrim.setGravity(Gravity.CENTER);
        headerScrim.setPadding(dp(22), dp(8), dp(22), dp(8));
        GradientDrawable scrimBg = new GradientDrawable();
        scrimBg.setColor(0x6E08060A);
        scrimBg.setCornerRadius(dp(14));
        headerScrim.setBackground(scrimBg);

        topGregorianDate = makeText(24, TEXT_IVORY, true);
        topGregorianDate.setGravity(Gravity.CENTER);
        topGregorianDate.setSingleLine(true);
        topGregorianDate.setShadowLayer(4f * getResources().getDisplayMetrics().density, 0, 1.5f, 0xEE000000);
        headerScrim.addView(topGregorianDate, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        topHinduSubtitle = makeText(15, GOLD_WARM, false);
        topHinduSubtitle.setGravity(Gravity.CENTER);
        topHinduSubtitle.setSingleLine(true);
        topHinduSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        topHinduSubtitle.setShadowLayer(3f * getResources().getDisplayMetrics().density, 0, 1.2f, 0xEE000000);
        topHinduSubtitle.setPadding(0, dp(3), 0, 0);
        headerScrim.addView(topHinduSubtitle, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams scrimLp = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        scrimLp.bottomMargin = dp(8);
        centerCol.addView(headerScrim, scrimLp);

        calMonthLabel = makeText(14, TEXT_SOFT, true);
        calMonthLabel.setGravity(Gravity.CENTER);
        calMonthLabel.setShadowLayer(3f * getResources().getDisplayMetrics().density, 0, 1f, 0xEE000000);
        calMonthLabel.setPadding(0, 0, 0, dp(6));
        centerCol.addView(calMonthLabel, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        // Horizontal Row: [Left Chevron ‹] + [7-Column Moon Orb Grid] + [Right Chevron ›]
        LinearLayout calWithFlanks = new LinearLayout(context);
        calWithFlanks.setOrientation(HORIZONTAL);
        calWithFlanks.setGravity(Gravity.CENTER_VERTICAL);
        calWithFlanks.setClipChildren(false);
        calWithFlanks.setClipToPadding(false);

        if (!dream) {
            btnLeftChevron = new CircleIconButtonView(context, CircleIconButtonView.TYPE_CHEVRON_LEFT, v -> shiftMonth(-1));
            btnLeftChevron.setId(View.generateViewId());
            btnLeftChevron.setNextFocusLeftId(btnLeftChevron.getId());
            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            leftLp.setMarginEnd(dp(14));
            calWithFlanks.addView(btnLeftChevron, leftLp);
        }

        LinearLayout gridCol = new LinearLayout(context);
        gridCol.setOrientation(VERTICAL);
        gridCol.setGravity(Gravity.CENTER_HORIZONTAL);
        gridCol.setClipChildren(false);
        gridCol.setClipToPadding(false);

        int screenW = context.getResources().getDisplayMetrics().widthPixels;
        int cellW = Math.min(dp(60), Math.max(dp(44), Math.round(screenW * 0.68f) / 7));
        int cellH = Math.round(cellW * 0.76f);

        String[] shortWk = weekdayHeaderLabels();
        LinearLayout wkRow = new LinearLayout(context);
        wkRow.setOrientation(HORIZONTAL);
        wkRow.setGravity(Gravity.CENTER);
        wkRow.setPadding(0, 0, 0, dp(2));
        for (int i = 0; i < 7; i++) {
            TextView w = makeText(11, (i == 0 || i == 6) ? GOLD_BRIGHT : TEXT_DIM, true);
            w.setGravity(Gravity.CENTER);
            w.setShadowLayer(2.5f * getResources().getDisplayMetrics().density, 0, 1f, 0xDD000000);
            w.setText(shortWk[i]);
            wkHeaders[i] = w;
            wkRow.addView(w, new LinearLayout.LayoutParams(cellW, dp(18)));
        }
        gridCol.addView(wkRow, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        for (int r = 0; r < 6; r++) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            if (r == 5) weekRow6 = row;
            for (int c = 0; c < 7; c++) {
                final int idx = r * 7 + c;
                LunarDayCellView orb = new LunarDayCellView(context);
                orb.setId(View.generateViewId());
                orb.setOnFocusChangeListener((v, hasFocus) -> {
                    if (hasFocus && orb.getDate() != null) {
                        lastHomeFocus = v;
                        selectDate(orb.getDate());
                    }
                });
                orb.setOnClickListener(v -> {
                    if (orb.getDate() != null) {
                        lastHomeFocus = v;
                        selectDate(orb.getDate());
                        openModal(MODAL_PANCHANG);
                    }
                });
                row.addView(orb, new LinearLayout.LayoutParams(cellW, cellH));
                moonCells[idx] = orb;
            }
            gridCol.addView(row, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }

        calWithFlanks.addView(gridCol, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        if (!dream) {
            btnRightChevron = new CircleIconButtonView(context, CircleIconButtonView.TYPE_CHEVRON_RIGHT, v -> shiftMonth(1));
            btnRightChevron.setId(View.generateViewId());
            btnRightChevron.setNextFocusRightId(btnRightChevron.getId());
            LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            rightLp.setMarginStart(dp(14));
            calWithFlanks.addView(btnRightChevron, rightLp);
        }

        centerCol.addView(calWithFlanks, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        // Bottom Row: 3 Circular Icon Orbs ("सुविचार", "पंचांग", "व्रत/पर्व")
        if (!dream) {
            LinearLayout tilesRow = new LinearLayout(context);
            tilesRow.setOrientation(HORIZONTAL);
            tilesRow.setGravity(Gravity.CENTER);
            tilesRow.setClipChildren(false);
            tilesRow.setClipToPadding(false);
            tilesRow.setPadding(dp(24), dp(10), dp(24), dp(4));

            String[] tileNames = tileLabels();
            int[] icons = {IconTileView.ICON_WISDOM, IconTileView.ICON_PANCHANG, IconTileView.ICON_VRAT};
            int[] modals = {MODAL_WISDOM, MODAL_PANCHANG, MODAL_VRAT};

            for (int i = 0; i < 3; i++) {
                final int targetModal = modals[i];
                IconTileView tile = new IconTileView(context, icons[i], tileNames[i]);
                tile.setId(View.generateViewId());
                tile.setOnFocusChangeListener((v, hasFocus) -> {
                    if (hasFocus) lastHomeFocus = v;
                });
                tile.setOnClickListener(v -> {
                    lastHomeFocus = v;
                    if (targetModal == MODAL_WISDOM) {
                        wisdomDayOfYear = selectedDate.getDayOfYear();
                    }
                    openModal(targetModal);
                });
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(82), dp(76));
                if (i < 2) tLp.setMarginEnd(dp(32));
                tilesRow.addView(tile, tLp);
                squareTiles[i] = tile;
            }
            centerCol.addView(tilesRow, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

            // Top-right focus wiring
            btnLocationChip.setNextFocusRightId(btnTodayPin.getId());
            btnLocationChip.setNextFocusLeftId(btnLocationChip.getId());
            btnLocationChip.setNextFocusUpId(btnLocationChip.getId());
            btnTodayPin.setNextFocusLeftId(btnLocationChip.getId());
            btnTodayPin.setNextFocusRightId(btnSettingsGear.getId());
            btnTodayPin.setNextFocusUpId(btnTodayPin.getId());
            btnSettingsGear.setNextFocusLeftId(btnTodayPin.getId());
            btnSettingsGear.setNextFocusRightId(btnSettingsGear.getId());
            btnSettingsGear.setNextFocusUpId(btnSettingsGear.getId());
        }

        layer.addView(centerCol, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        return layer;
    }

    // -------------------------------------------------------------------------
    // 2. FULL-SCREEN SACRED BHOJPATRA MANUSCRIPT LAYER (सुविचार)
    // -------------------------------------------------------------------------
    private FrameLayout buildFullScreenWisdomLayer(Context context) {
        FrameLayout screen = new FrameLayout(context);
        screen.setClickable(true);

        SacredBackdropView suvicharBg = new SacredBackdropView(context, true);
        screen.addView(suvicharBg, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout page = new LinearLayout(context);
        page.setOrientation(VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setClipChildren(false);
        page.setClipToPadding(false);
        page.setPadding(dp(138), dp(70), dp(138), dp(68));

        TextView emblem = makeText(14, 0xFFD8A858, true);
        emblem.setText("✦   आज का सुविचार   ✦");
        emblem.setGravity(Gravity.CENTER);
        emblem.setShadowLayer(4f * getResources().getDisplayMetrics().density, 0, 1.5f, 0xE6221004);
        page.addView(emblem);

        wisSource = makeText(12, 0xFFC8A06A, false);
        wisSource.setGravity(Gravity.CENTER);
        wisSource.setShadowLayer(3f * getResources().getDisplayMetrics().density, 0, 1f, 0xE6221004);
        wisSource.setPadding(0, dp(4), 0, dp(12));
        page.addView(wisSource);

        wisSanskrit = makeText(21, 0xFFFFE599, true);
        wisSanskrit.setGravity(Gravity.CENTER);
        wisSanskrit.setLineSpacing(dp(5), 1.0f);
        wisSanskrit.setShadowLayer(5f * getResources().getDisplayMetrics().density, 0, 1.8f, 0xF01E0E04);
        wisSanskrit.setPadding(dp(20), dp(2), dp(20), dp(12));
        page.addView(wisSanskrit, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView divider = makeText(13, 0xFFCFA258, false);
        divider.setText("──────────   ✦   ──────────");
        divider.setGravity(Gravity.CENTER);
        divider.setShadowLayer(3f * getResources().getDisplayMetrics().density, 0, 1f, 0xE6221004);
        divider.setPadding(0, 0, 0, dp(10));
        page.addView(divider);

        wisHindi = makeText(16, 0xFFF2DEC0, false);
        wisHindi.setGravity(Gravity.CENTER);
        wisHindi.setLineSpacing(dp(4), 1.0f);
        wisHindi.setShadowLayer(4f * getResources().getDisplayMetrics().density, 0, 1.5f, 0xF01E0E04);
        wisHindi.setPadding(dp(24), 0, dp(24), dp(10));
        page.addView(wisHindi, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        wisEnglish = makeText(13, 0xFFD4B894, false);
        wisEnglish.setGravity(Gravity.CENTER);
        wisEnglish.setLineSpacing(dp(3), 1.0f);
        wisEnglish.setShadowLayer(4f * getResources().getDisplayMetrics().density, 0, 1.5f, 0xF01E0E04);
        wisEnglish.setPadding(dp(24), 0, dp(24), dp(14));
        page.addView(wisEnglish, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        actions.setClipChildren(false);
        actions.setClipToPadding(false);

        wisShuffleBtn = new CircleIconButtonView(context, CircleIconButtonView.TYPE_REFRESH, v -> {
            wisdomDayOfYear = ((wisdomDayOfYear % 365) + 1);
            refreshActiveModal();
        });
        wisShuffleBtn.setId(View.generateViewId());

        wisCloseBtn = new CircleIconButtonView(context, CircleIconButtonView.TYPE_CLOSE, v -> closeModal());
        wisCloseBtn.setId(View.generateViewId());

        wisShuffleBtn.setNextFocusLeftId(wisShuffleBtn.getId());
        wisShuffleBtn.setNextFocusRightId(wisCloseBtn.getId());
        wisShuffleBtn.setNextFocusUpId(wisShuffleBtn.getId());
        wisShuffleBtn.setNextFocusDownId(wisShuffleBtn.getId());

        wisCloseBtn.setNextFocusLeftId(wisShuffleBtn.getId());
        wisCloseBtn.setNextFocusRightId(wisCloseBtn.getId());
        wisCloseBtn.setNextFocusUpId(wisCloseBtn.getId());
        wisCloseBtn.setNextFocusDownId(wisCloseBtn.getId());

        actions.addView(wisShuffleBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
        addSpacer(actions, 20, 1);
        actions.addView(wisCloseBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));
        page.addView(actions);

        screen.addView(page, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER));
        return screen;
    }

    // -------------------------------------------------------------------------
    // 3. COMPACT TRANSLUCENT FROSTED GLASS MODAL OVERLAY (पंचांग & व्रत/पर्व)
    // -------------------------------------------------------------------------
    private FrameLayout buildModalOverlayLayer(Context context) {
        FrameLayout overlay = new FrameLayout(context);
        overlay.setBackgroundColor(0xD8050408); // 85% dim so Home never distracts behind popup
        overlay.setClipChildren(false);
        overlay.setClipToPadding(false);
        overlay.setClickable(true);

        panchangCard = buildPanchangSunPathModal(context);
        vratCard = buildVratMinimalModal(context);

        int screenW = context.getResources().getDisplayMetrics().widthPixels;
        int panWidth = Math.min(dp(810), Math.round(screenW * 0.90f));
        int vratWidth = Math.min(dp(660), Math.round(screenW * 0.84f));

        overlay.addView(panchangCard, new LayoutParams(panWidth, LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        overlay.addView(vratCard, new LayoutParams(vratWidth, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        return overlay;
    }

    private GradientDrawable makeFrostedGlassCard() {
        GradientDrawable glass = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xDD1E1822, 0xEA120F17}
        );
        glass.setCornerRadius(dp(22));
        glass.setStroke(dp(1), 0x55FFFBEB);
        return glass;
    }

    // MODAL 2: Compact Frosted Glass Panchang Card (6 Cards + Insight + On-Demand Extras Button)
    private LinearLayout buildPanchangSunPathModal(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setPadding(dp(24), dp(16), dp(24), dp(16));
        card.setBackground(makeFrostedGlassCard());

        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setClipChildren(false);
        topRow.setClipToPadding(false);
        topRow.setPadding(0, 0, 0, dp(8));

        panDateTitle = makeText(16, TEXT_IVORY, true);
        panDateTitle.setSingleLine(true);
        panDateTitle.setEllipsize(TextUtils.TruncateAt.END);
        topRow.addView(panDateTitle, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        panSunMoonBadges = makeText(12, GOLD_WARM, true);
        topRow.addView(panSunMoonBadges);

        addSpacer(topRow, 10, 1);
        btnExtrasToggle = makePillButton(extrasButtonLabel(), v -> {
            showExtras = !showExtras;
            btnExtrasToggle.setText(extrasButtonLabel());
            if (extrasDetailBar != null) {
                extrasDetailBar.setVisibility(showExtras ? View.VISIBLE : View.GONE);
            }
        });
        btnExtrasToggle.setId(View.generateViewId());
        topRow.addView(btnExtrasToggle);

        addSpacer(topRow, 10, 1);
        panCloseBtn = new CircleIconButtonView(context, CircleIconButtonView.TYPE_CLOSE, v -> closeModal());
        panCloseBtn.setId(View.generateViewId());
        topRow.addView(panCloseBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));
        card.addView(topRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Compact 12h Solar Arc
        LinearLayout arcBox = new LinearLayout(context);
        arcBox.setOrientation(VERTICAL);
        GradientDrawable arcBg = new GradientDrawable();
        arcBg.setColor(0x990A080C);
        arcBg.setCornerRadius(dp(14));
        arcBg.setStroke(dp(1), 0x33FFFFFF);
        arcBox.setBackground(arcBg);

        solarArcView = new SolarArcView(context);
        solarArcView.setId(View.generateViewId());
        solarArcView.setOnTimeSimListener((mins, live) -> {
            simMinutes = mins;
            isLiveSim = live;
            updateLimbInsightText();
        });
        arcBox.addView(solarArcView, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(132)));
        card.addView(arcBox, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Single Horizontal Row of 6 Focusable Glass Limb Pills (1 x 6)
        LinearLayout row6 = new LinearLayout(context);
        row6.setOrientation(HORIZONTAL);
        row6.setPadding(0, dp(12), 0, dp(8));

        for (int i = 0; i < 6; i++) {
            final int limbIdx = i;
            LinearLayout pill = new LinearLayout(context);
            pill.setId(View.generateViewId());
            pill.setOrientation(VERTICAL);
            pill.setGravity(Gravity.CENTER_HORIZONTAL);
            pill.setPadding(dp(6), dp(8), dp(6), dp(8));
            pill.setFocusable(true);
            pill.setFocusableInTouchMode(true);
            styleGlassPill(pill, i == 5, false);

            pill.setOnFocusChangeListener((v, hasFocus) -> {
                styleGlassPill(pill, limbIdx == 5, hasFocus);
                if (hasFocus) {
                    focusedLimbIndex = limbIdx;
                    updateLimbInsightText();
                }
            });

            TextView lbl = makeText(10, TEXT_DIM, false);
            lbl.setSingleLine(true);
            pill.addView(lbl);
            limbRowLabels[i] = lbl;

            TextView val = makeText(13, i == 5 ? GREEN_GOOD : TEXT_IVORY, true);
            val.setSingleLine(true);
            val.setEllipsize(TextUtils.TruncateAt.END);
            val.setPadding(0, dp(2), 0, dp(1));
            pill.addView(val);
            limbRowMain[i] = val;

            TextView sub = makeText(10, i == 5 ? RED_RAHU : GOLD_WARM, false);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            pill.addView(sub);
            limbRowSub[i] = sub;

            limbPills[i] = pill;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < 5) lp.setMarginEnd(dp(6));
            row6.addView(pill, lp);
        }

        // Focus wiring inside compact 1x6 Panchang Modal
        btnExtrasToggle.setNextFocusRightId(panCloseBtn.getId());
        btnExtrasToggle.setNextFocusDownId(solarArcView.getId());
        btnExtrasToggle.setNextFocusUpId(btnExtrasToggle.getId());
        panCloseBtn.setNextFocusLeftId(btnExtrasToggle.getId());
        panCloseBtn.setNextFocusDownId(solarArcView.getId());
        panCloseBtn.setNextFocusUpId(panCloseBtn.getId());
        panCloseBtn.setNextFocusRightId(panCloseBtn.getId());

        solarArcView.setNextFocusUpId(btnExtrasToggle.getId());
        solarArcView.setNextFocusDownId(limbPills[0].getId());

        for (int i = 0; i < 6; i++) {
            limbPills[i].setNextFocusUpId(solarArcView.getId());
            limbPills[i].setNextFocusDownId(btnExtrasToggle.getId());
            limbPills[i].setNextFocusLeftId(limbPills[Math.max(0, i - 1)].getId());
            limbPills[i].setNextFocusRightId(limbPills[Math.min(5, i + 1)].getId());
        }

        card.addView(row6, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        limbInsightBar = makeText(12, GOLD_WARM, false);
        limbInsightBar.setGravity(Gravity.CENTER);
        limbInsightBar.setPadding(dp(12), dp(7), dp(12), dp(7));
        GradientDrawable inBg = new GradientDrawable();
        inBg.setColor(0x880B090F);
        inBg.setCornerRadius(dp(10));
        inBg.setStroke(dp(1), 0x33FFFFFF);
        limbInsightBar.setBackground(inBg);
        card.addView(limbInsightBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // Expandable Extras section (Brahma, Vijay, Godhuli, Yamaganda, Gulika, Choghadiya)
        extrasDetailBar = makeText(12, TEXT_SOFT, false);
        extrasDetailBar.setGravity(Gravity.CENTER);
        extrasDetailBar.setLineSpacing(dp(3), 1f);
        extrasDetailBar.setPadding(dp(12), dp(7), dp(12), dp(4));
        extrasDetailBar.setVisibility(View.GONE);
        card.addView(extrasDetailBar, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        return card;
    }

    private void styleGlassPill(LinearLayout pill, boolean greenAccent, boolean focused) {
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(focused ? 0xCC332214 : 0x771A1622);
        pBg.setCornerRadius(dp(12));
        pBg.setStroke(dp(focused ? 2 : 1), focused ? ACCENT_AMBER : (greenAccent ? 0x8810B981 : 0x38FFFFFF));
        pill.setBackground(pBg);
    }

    // MODAL 3: Vrat/Parva Popup
    private LinearLayout buildVratMinimalModal(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setPadding(dp(26), dp(22), dp(26), dp(18));
        card.setBackground(makeFrostedGlassCard());

        vratDateHeader = makeText(13, GOLD_WARM, false);
        vratDateHeader.setGravity(Gravity.CENTER);
        card.addView(vratDateHeader);

        vratMainTitle = makeText(20, TEXT_IVORY, true);
        vratMainTitle.setGravity(Gravity.CENTER);
        vratMainTitle.setPadding(0, dp(8), 0, dp(6));
        card.addView(vratMainTitle);

        vratRuleBody = makeText(14, TEXT_SOFT, false);
        vratRuleBody.setGravity(Gravity.CENTER);
        vratRuleBody.setLineSpacing(dp(4), 1.0f);
        vratRuleBody.setPadding(dp(8), dp(2), dp(8), dp(8));
        card.addView(vratRuleBody);

        vratMoonBadge = makeText(13, GOLD_BRIGHT, true);
        vratMoonBadge.setGravity(Gravity.CENTER);
        vratMoonBadge.setPadding(0, 0, 0, dp(12));
        card.addView(vratMoonBadge);

        vratUpcomingHeader = makeText(11, TEXT_DIM, true);
        vratUpcomingHeader.setGravity(Gravity.CENTER);
        vratUpcomingHeader.setPadding(0, 0, 0, dp(6));
        card.addView(vratUpcomingHeader);

        LinearLayout upRow = new LinearLayout(context);
        upRow.setOrientation(HORIZONTAL);
        upRow.setClipChildren(false);
        upRow.setClipToPadding(false);
        upRow.setPadding(0, 0, 0, dp(14));

        for (int i = 0; i < 4; i++) {
            final int uIdx = i;
            LinearLayout uPill = new LinearLayout(context);
            uPill.setId(View.generateViewId());
            uPill.setOrientation(VERTICAL);
            uPill.setGravity(Gravity.CENTER);
            uPill.setPadding(dp(8), dp(8), dp(8), dp(8));
            uPill.setFocusable(true);
            uPill.setFocusableInTouchMode(true);
            styleGlassPill(uPill, false, false);

            uPill.setOnFocusChangeListener((v, hasFocus) -> styleGlassPill(uPill, false, hasFocus));
            uPill.setOnClickListener(v -> {
                if (uIdx < upcomingFestDates.size()) {
                    jumpToDate(upcomingFestDates.get(uIdx));
                    refreshActiveModal();
                }
            });

            TextView ut = makeText(12, TEXT_IVORY, true);
            ut.setSingleLine(true);
            ut.setEllipsize(TextUtils.TruncateAt.END);
            ut.setGravity(Gravity.CENTER);
            uPill.addView(ut);
            upcomingTitles[i] = ut;

            TextView ud = makeText(11, GOLD_WARM, false);
            ud.setSingleLine(true);
            ud.setGravity(Gravity.CENTER);
            ud.setPadding(0, dp(2), 0, 0);
            uPill.addView(ud);
            upcomingDates[i] = ud;

            upcomingPills[i] = uPill;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            if (i < 3) lp.setMarginEnd(dp(8));
            upRow.addView(uPill, lp);
        }
        card.addView(upRow, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        vratCloseBtn = new CircleIconButtonView(context, CircleIconButtonView.TYPE_CLOSE, v -> closeModal());
        vratCloseBtn.setId(View.generateViewId());
        card.addView(vratCloseBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        for (int i = 0; i < 4; i++) {
            upcomingPills[i].setNextFocusUpId(upcomingPills[i].getId());
            upcomingPills[i].setNextFocusDownId(vratCloseBtn.getId());
            upcomingPills[i].setNextFocusLeftId(upcomingPills[Math.max(0, i - 1)].getId());
            upcomingPills[i].setNextFocusRightId(upcomingPills[Math.min(3, i + 1)].getId());
        }
        vratCloseBtn.setNextFocusUpId(upcomingPills[0].getId());
        vratCloseBtn.setNextFocusDownId(vratCloseBtn.getId());
        vratCloseBtn.setNextFocusLeftId(upcomingPills[0].getId());
        vratCloseBtn.setNextFocusRightId(upcomingPills[3].getId());

        return card;
    }

    // -------------------------------------------------------------------------
    // 4. STATE, FOCUS WIRING & RENDERING
    // -------------------------------------------------------------------------
    void start() {
        handler.removeCallbacks(tick);
        followDateChange();
        rebuildCalendarAndHeader();
        if (!dream) {
            post(this::focusSelectedMoonOrb);
        }
        tick.run();
    }

    void stop() {
        handler.removeCallbacksAndMessages(null);
    }

    void shiftMonth(int delta) {
        if (activeModal != MODAL_NONE) return;
        boolean keepLeftFocus = btnLeftChevron != null && btnLeftChevron.hasFocus();
        boolean keepRightFocus = btnRightChevron != null && btnRightChevron.hasFocus();

        followDateChange();
        monthOffset += delta;
        LocalDate today = LocalDate.now(place.zoneId());
        LocalDate targetMonthFirst = today.withDayOfMonth(1).plusMonths(monthOffset);
        int dom = Math.min(selectedDate.getDayOfMonth(), targetMonthFirst.lengthOfMonth());
        selectedDate = (monthOffset == 0) ? today : targetMonthFirst.withDayOfMonth(dom);
        rebuildCalendarAndHeader();

        if (keepLeftFocus && btnLeftChevron != null) {
            btnLeftChevron.requestFocus();
        } else if (keepRightFocus && btnRightChevron != null) {
            btnRightChevron.requestFocus();
        } else {
            focusSelectedMoonOrb();
        }
    }

    void jumpToToday() {
        followDateChange();
        monthOffset = 0;
        ZonedDateTime now = ZonedDateTime.now(place.zoneId());
        selectedDate = now.toLocalDate();
        simMinutes = now.getHour() * 60 + now.getMinute();
        isLiveSim = true;
        rebuildCalendarAndHeader();
        focusSelectedMoonOrb();
    }

    private void jumpToDate(LocalDate target) {
        followDateChange();
        LocalDate todayFirst = LocalDate.now(place.zoneId()).withDayOfMonth(1);
        LocalDate targetFirst = target.withDayOfMonth(1);
        monthOffset = (targetFirst.getYear() - todayFirst.getYear()) * 12
                + (targetFirst.getMonthValue() - todayFirst.getMonthValue());
        selectedDate = target;
        rebuildCalendarAndHeader();
    }

    private void selectDate(LocalDate d) {
        selectedDate = d;
        for (LunarDayCellView orb : moonCells) {
            if (orb != null && orb.getDate() != null) {
                orb.setSelectedDay(d.equals(orb.getDate()));
            }
        }
        updateHeaderAndTileBadges();
    }

    private void focusSelectedMoonOrb() {
        for (LunarDayCellView orb : moonCells) {
            if (orb != null && selectedDate.equals(orb.getDate())) {
                orb.requestFocus();
                return;
            }
        }
    }

    private void openModal(int modal) {
        this.activeModal = modal;
        homeLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);

        if (modal == MODAL_WISDOM) {
            homeLayer.setVisibility(View.INVISIBLE);
            modalOverlayLayer.setVisibility(View.GONE);
            modalOverlayLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            wisdomFullScreenLayer.setVisibility(View.VISIBLE);
            wisdomFullScreenLayer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            refreshActiveModal();
            wisShuffleBtn.requestFocus();
        } else {
            homeLayer.setVisibility(View.VISIBLE);
            wisdomFullScreenLayer.setVisibility(View.GONE);
            wisdomFullScreenLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            modalOverlayLayer.setVisibility(View.VISIBLE);
            modalOverlayLayer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            panchangCard.setVisibility(modal == MODAL_PANCHANG ? View.VISIBLE : View.GONE);
            vratCard.setVisibility(modal == MODAL_VRAT ? View.VISIBLE : View.GONE);
            refreshActiveModal();
            if (modal == MODAL_PANCHANG) {
                solarArcView.requestFocus();
            } else if (modal == MODAL_VRAT) {
                if (upcomingPills[0].getVisibility() == View.VISIBLE) {
                    upcomingPills[0].requestFocus();
                } else {
                    vratCloseBtn.requestFocus();
                }
            }
        }
    }

    private void closeModal() {
        this.activeModal = MODAL_NONE;
        wisdomFullScreenLayer.setVisibility(View.GONE);
        wisdomFullScreenLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        modalOverlayLayer.setVisibility(View.GONE);
        modalOverlayLayer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);

        homeLayer.setVisibility(View.VISIBLE);
        homeLayer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        if (lastHomeFocus != null) {
            lastHomeFocus.requestFocus();
        } else {
            focusSelectedMoonOrb();
        }
    }

    private void rebuildCalendarAndHeader() {
        if (btnLocationChip != null) {
            btnLocationChip.setText(formatLocationChipText(place, selectedDate, langMode));
            btnLocationChip.setContentDescription("Location " + place.name + ", timezone " + place.timezone);
        }

        LocalDate today = LocalDate.now(place.zoneId());
        LocalDate firstOfMonth = today.withDayOfMonth(1).plusMonths(monthOffset);
        int length = firstOfMonth.lengthOfMonth();
        int lead = firstOfMonth.getDayOfWeek().getValue() % 7;

        String gregMonth = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH).format(firstOfMonth);
        calMonthLabel.setText(gregMonth);

        boolean needRow6 = (lead + length) > 35;
        if (weekRow6 != null) weekRow6.setVisibility(needRow6 ? View.VISIBLE : View.GONE);

        int firstActiveId = View.NO_ID;
        int lastActiveId = View.NO_ID;

        for (int i = 0; i < 42; i++) {
            LunarDayCellView orb = moonCells[i];
            int dayNum = i - lead + 1;
            if (dayNum < 1 || dayNum > length) {
                orb.bind(null, null, false, false);
                continue;
            }
            if (firstActiveId == View.NO_ID) firstActiveId = orb.getId();
            lastActiveId = orb.getId();

            if (!dream) {
                int col = i % 7;
                if (col == 0 || dayNum == 1) {
                    orb.setNextFocusLeftId(btnLeftChevron.getId());
                } else {
                    orb.setNextFocusLeftId(View.NO_ID);
                }
                if (col == 6 || dayNum == length) {
                    orb.setNextFocusRightId(btnRightChevron.getId());
                } else {
                    orb.setNextFocusRightId(View.NO_ID);
                }
            }
        }

        if (!dream && btnLeftChevron != null && btnRightChevron != null) {
            btnLeftChevron.setNextFocusRightId(firstActiveId);
            btnRightChevron.setNextFocusLeftId(lastActiveId);
        }

        final int gen = renderGeneration.incrementAndGet();
        final LocationStore.Place placeSnap = this.place;
        final LocalDate selectedSnap = this.selectedDate;
        final int langSnap = this.langMode;

        monthCalcExecutor.execute(() -> {
            PanchangEngine.DayPanchang[] monthDays = new PanchangEngine.DayPanchang[length];
            for (int dIdx = 0; dIdx < length; dIdx++) {
                if (gen != renderGeneration.get()) return;
                monthDays[dIdx] = PanchangEngine.calculate(firstOfMonth.plusDays(dIdx), placeSnap);
            }
            if (gen != renderGeneration.get()) return;
            PanchangEngine.calculate(selectedSnap, placeSnap);
            handler.post(() -> {
                if (gen != renderGeneration.get()) return;
                PanchangEngine.DayPanchang firstDp = monthDays[0];
                PanchangEngine.DayPanchang midDp = monthDays[Math.min(14, length - 1)];
                PanchangEngine.DayPanchang lastDp = monthDays[length - 1];

                backdropView.setHindiMonth(midDp.monthIndex);

                boolean enOnly = langSnap == LocationStore.LANG_ENGLISH;
                String mStart = enOnly ? firstDp.monthEn : firstDp.monthHi;
                String mEnd = enOnly ? lastDp.monthEn : lastDp.monthHi;
                String hindiSpan = firstDp.monthIndex == lastDp.monthIndex ? mStart : (mStart + " – " + mEnd);
                calMonthLabel.setText(gregMonth + "   ·   " + hindiSpan);

                for (int i = 0; i < 42; i++) {
                    int dayNum = i - lead + 1;
                    if (dayNum < 1 || dayNum > length) continue;
                    LocalDate d = firstOfMonth.plusDays(dayNum - 1);
                    LunarDayCellView orb = moonCells[i];
                    orb.setLanguageMode(langSnap);
                    orb.bind(d, monthDays[dayNum - 1], d.equals(today), d.equals(selectedSnap));
                }
                updateHeaderAndTileBadges();
            });
        });
        if (activeModal != MODAL_NONE) refreshActiveModal();
    }

    private void updateHeaderAndTileBadges() {
        PanchangEngine.DayPanchang dp = PanchangEngine.calculate(selectedDate, place);
        backdropView.setHindiMonth(dp.monthIndex);

        String gregLine = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH).format(selectedDate);
        topGregorianDate.setText(gregLine);

        if (langMode == LocationStore.LANG_ENGLISH) {
            topHinduSubtitle.setText(
                    "Vikram Samvat " + dp.vikramSamvat
                    + "   ·   " + dp.monthEn + " " + dp.pakshaEn + " " + dp.tithiEn
                    + "   ·   " + dp.varaEn
            );
        } else if (langMode == LocationStore.LANG_HINDI) {
            topHinduSubtitle.setText(
                    "विक्रम संवत " + PanchangEngine.toDevanagariDigits(dp.vikramSamvat)
                    + "   ·   " + dp.monthHi + " " + dp.pakshaHi + " " + dp.tithiHi
                    + "   ·   " + dp.varaHi
            );
        } else {
            topHinduSubtitle.setText(
                    "विक्रम संवत " + PanchangEngine.toDevanagariDigits(dp.vikramSamvat)
                    + "   ·   " + dp.monthHi + " " + dp.pakshaHi + " " + dp.tithiHi
                    + " (" + dp.tithiEn + ")"
                    + "   ·   " + dp.varaHi
            );
        }

        if (!dream && squareTiles[2] != null) {
            squareTiles[2].setBadgeDot(!dp.festivalsHi.isEmpty() || dp.hasVratBanner);
        }
    }

    private void refreshActiveModal() {
        boolean hiOnly = langMode == LocationStore.LANG_HINDI;
        boolean enOnly = langMode == LocationStore.LANG_ENGLISH;
        if (activeModal == MODAL_WISDOM) {
            Wisdom365.Thought t = Wisdom365.forDayOfYear(wisdomDayOfYear);
            wisSource.setText(t.sourceHi + "   •   " + t.sourceEn);
            wisSanskrit.setText(t.verse);
            wisHindi.setText(t.meaningHi);
            wisEnglish.setText(t.meaningEn);
            wisHindi.setVisibility(View.VISIBLE);
            wisEnglish.setVisibility(View.VISIBLE);
        } else if (activeModal == MODAL_PANCHANG) {
            PanchangEngine.DayPanchang dp = PanchangEngine.calculate(selectedDate, place);
            String dStr = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(selectedDate);
            panDateTitle.setText(dStr + "  ·  " + (enOnly
                    ? (dp.monthEn + " " + dp.pakshaEn + " " + dp.tithiEn)
                    : (dp.monthHi + " " + dp.pakshaHi + " " + dp.tithiHi)));
            panSunMoonBadges.setText(enOnly
                    ? ("☀ " + dp.sunriseFormatted + "   ☾ " + dp.sunsetFormatted + "   ◑ " + dp.moonriseFormatted)
                    : ("☀ " + dp.sunriseFormatted + "   ☾ " + dp.sunsetFormatted + "   ◑ " + dp.moonriseFormatted));

            solarArcView.bind(dp, simMinutes, isLiveSim, langMode);

            String till = enOnly ? "till " : "";
            String tak = enOnly ? "" : " तक";

            limbRowLabels[0].setText(enOnly ? "Tithi" : (hiOnly ? "तिथि" : "तिथि · Tithi"));
            limbRowMain[0].setText(enOnly ? dp.tithiEn : (hiOnly ? dp.tithiHi : (dp.tithiHi + " (" + dp.tithiEn + ")")));
            limbRowSub[0].setText(till + dp.tithiEndFormatted + tak);

            limbRowLabels[1].setText(enOnly ? "Vara" : (hiOnly ? "वार" : "वार · Vara"));
            limbRowMain[1].setText(enOnly ? dp.varaEn : dp.varaHi);
            limbRowSub[1].setText(hiOnly ? dp.moonRashiHi : dp.varaEn);

            limbRowLabels[2].setText(enOnly ? "Nakshatra" : (hiOnly ? "नक्षत्र" : "नक्षत्र · Nakshatra"));
            limbRowMain[2].setText(enOnly ? dp.nakshatraEn : dp.nakshatraHi);
            limbRowSub[2].setText(till + dp.nakshatraEndFormatted + tak);

            limbRowLabels[3].setText(enOnly ? "Yoga" : (hiOnly ? "योग" : "योग · Yoga"));
            limbRowMain[3].setText(enOnly ? dp.yogaEn : dp.yogaHi);
            limbRowSub[3].setText(till + dp.yogaEndFormatted + tak);

            limbRowLabels[4].setText(enOnly ? "Karana" : (hiOnly ? "करण" : "करण · Karana"));
            limbRowMain[4].setText(enOnly ? dp.karanaEn : dp.karanaHi);
            limbRowSub[4].setText(till + dp.karanaEndFormatted + tak);

            limbRowLabels[5].setText(enOnly ? "Shubh / Rahu" : "शुभ / राहु");
            limbRowMain[5].setText(dp.abhijitFormatted);
            limbRowSub[5].setText((enOnly ? "Rahu: " : "राहु: ") + dp.rahuKaalFormatted);

            if (extrasDetailBar != null) {
                extrasDetailBar.setText(enOnly
                        ? ("Brahma: " + dp.brahmaMuhuratFormatted + "  ·  Vijay: " + dp.vijayMuhuratFormatted
                        + "  ·  Godhuli: " + dp.godhuliMuhuratFormatted + "  ·  Yamaganda: " + dp.yamagandaFormatted
                        + "\nGulika: " + dp.gulikaFormatted + "  ·  Day: " + dp.dayLengthFormatted
                        + "  ·  Choghadiya: " + (dp.shubhaChoghadiyaSummary.isEmpty() ? "—" : dp.shubhaChoghadiyaSummary))
                        : ("ब्रह्म: " + dp.brahmaMuhuratFormatted + "  ·  विजय: " + dp.vijayMuhuratFormatted
                        + "  ·  गोधूलि: " + dp.godhuliMuhuratFormatted + "  ·  यमगण्ड: " + dp.yamagandaFormatted
                        + "\nगुलिक: " + dp.gulikaFormatted + "  ·  दिनमान: " + dp.dayLengthFormatted
                        + "  ·  शुभ चौघड़िया: " + (dp.shubhaChoghadiyaSummary.isEmpty() ? "—" : dp.shubhaChoghadiyaSummary)));
                extrasDetailBar.setVisibility(showExtras ? View.VISIBLE : View.GONE);
            }
            if (btnExtrasToggle != null) {
                btnExtrasToggle.setText(extrasButtonLabel());
            }

            updateLimbInsightText();
        } else if (activeModal == MODAL_VRAT) {
            PanchangEngine.DayPanchang dp = PanchangEngine.calculate(selectedDate, place);
            String dStr = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).format(selectedDate);
            vratDateHeader.setText("✦   " + dStr + "   ·   " + (enOnly
                    ? (dp.monthEn + " " + dp.pakshaEn + " " + dp.tithiEn)
                    : (dp.monthHi + " " + dp.pakshaHi + " " + dp.tithiHi)));

            if (!dp.festivalsHi.isEmpty()) {
                vratMainTitle.setText(enOnly ? dp.festivalsEn.get(0)
                        : (hiOnly ? dp.festivalsHi.get(0) : (dp.festivalsHi.get(0) + "  (" + dp.festivalsEn.get(0) + ")")));
                if (dp.hasVratBanner) {
                    vratRuleBody.setText(enOnly ? dp.vratRuleEn : (hiOnly ? dp.vratRuleHi : (dp.vratRuleHi + "\n" + dp.vratRuleEn)));
                } else {
                    vratRuleBody.setText(enOnly
                            ? ("Abhijit Muhurat: " + dp.abhijitFormatted + "   ·   Evening Sandhya: " + dp.godhuliMuhuratFormatted)
                            : ("पूजा शुभ मुहूर्त (अभिजीत): " + dp.abhijitFormatted + "   ·   सायं संध्या आरती: " + dp.godhuliMuhuratFormatted));
                }
            } else if (dp.hasVratBanner) {
                vratMainTitle.setText(enOnly ? dp.vratTitleEn
                        : (hiOnly ? dp.vratTitleHi : (dp.vratTitleHi + "  (" + dp.vratTitleEn + ")")));
                vratRuleBody.setText(enOnly ? dp.vratRuleEn : (hiOnly ? dp.vratRuleHi : (dp.vratRuleHi + "\n" + dp.vratRuleEn)));
            } else {
                vratMainTitle.setText(enOnly ? "No major Vrat or Festival today" : "आज कोई प्रमुख व्रत या पर्व नहीं है");
                vratRuleBody.setText(enOnly
                        ? ("Morning Sandhya: " + dp.pratahSandhyaFormatted + "   ·   Evening Godhuli: " + dp.godhuliMuhuratFormatted)
                        : ("नित्य प्रातः संध्या: " + dp.pratahSandhyaFormatted + "   ·   सायं गोधूलि आरती: " + dp.godhuliMuhuratFormatted));
            }

            String moonLine;
            if (dp.moonriseMin >= dp.sunriseMin && dp.moonriseMin < dp.sunsetMin) {
                moonLine = enOnly
                        ? ("◑ Evening Moon (Set: " + dp.moonsetFormatted + " · Rise: " + dp.moonriseFormatted + ")")
                        : ("◑ सायं चन्द्र दर्शन (अस्त: " + dp.moonsetFormatted + " · उदय: " + dp.moonriseFormatted + ")");
            } else {
                moonLine = (enOnly ? "◑ Night Moonrise: " : "◑ रात्रि चन्द्रोदय: ") + dp.moonriseFormatted;
            }
            vratMoonBadge.setText(moonLine + (enOnly ? "     ·     ☀ Sunrise: " : "     ·     ☀ सूर्योदय: ") + dp.sunriseFormatted);
            if (vratUpcomingHeader != null) {
                vratUpcomingHeader.setText(enOnly ? "UPCOMING FESTIVALS & VRATS" : "आगामी व्रत एवं पर्व");
            }

            upcomingFestDates.clear();
            List<PanchangEngine.DayPanchang> upDps = new ArrayList<>();
            for (int step = 1; step <= 65 && upcomingFestDates.size() < 4; step++) {
                LocalDate cand = selectedDate.plusDays(step);
                PanchangEngine.DayPanchang cdp = PanchangEngine.calculate(cand, place);
                if (!cdp.festivalsHi.isEmpty()) {
                    upcomingFestDates.add(cand);
                    upDps.add(cdp);
                }
            }
            for (int i = 0; i < 4; i++) {
                if (i < upcomingFestDates.size()) {
                    LocalDate fd = upcomingFestDates.get(i);
                    PanchangEngine.DayPanchang fdp = upDps.get(i);
                    long days = ChronoUnit.DAYS.between(selectedDate, fd);
                    String fmt = SHORT_FEST_DATE_FMT.format(fd);
                    upcomingTitles[i].setText(enOnly ? fdp.festivalsEn.get(0) : fdp.festivalsHi.get(0));
                    upcomingDates[i].setText(fmt + " · " + days + "d");
                } else {
                    upcomingTitles[i].setText("—");
                    upcomingDates[i].setText("");
                }
            }
        }
    }

    private void updateLimbInsightText() {
        if (limbInsightBar == null) return;
        PanchangEngine.DayPanchang dp = PanchangEngine.calculate(selectedDate, place);
        limbInsightBar.setText(explainLimb(dp, focusedLimbIndex, langMode));
    }

    // -------------------------------------------------------------------------
    // 5. UI HELPERS & LOCALIZATION
    // -------------------------------------------------------------------------
    private TextView makeText(int sizeSp, int color, boolean bold) {
        TextView tv = new TextView(getContext());
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        tv.setIncludeFontPadding(false);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private TextView makePillButton(String text, OnClickListener onClick) {
        TextView btn = makeText(12, TEXT_SOFT, true);
        btn.setText(text);
        btn.setPadding(dp(14), dp(6), dp(14), dp(6));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(true);
        stylePill(btn, false);
        btn.setOnFocusChangeListener((v, hasFocus) -> stylePill(btn, hasFocus));
        btn.setOnClickListener(onClick);
        return btn;
    }

    private void stylePill(TextView btn, boolean focused) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(focused ? 0xCC332214 : 0xAA16100C);
        gd.setCornerRadius(dp(999));
        gd.setStroke(dp(focused ? 2 : 1), focused ? GOLD_BRIGHT : 0x66785634);
        btn.setBackground(gd);
        btn.setTextColor(focused ? GOLD_WARM : TEXT_IVORY);
    }

    private void addSpacer(LinearLayout parent, int wDp, int hDp) {
        View v = new View(getContext());
        parent.addView(v, new LinearLayout.LayoutParams(dp(wDp), dp(hDp)));
    }

    private String todayPillLabel() {
        if (langMode == LocationStore.LANG_HINDI) return "आज";
        if (langMode == LocationStore.LANG_ENGLISH) return "Today";
        return "आज · Today";
    }

    private String extrasButtonLabel() {
        if (langMode == LocationStore.LANG_HINDI) return showExtras ? "अन्य −" : "अन्य +";
        return showExtras ? "Extras −" : "Extras +";
    }

    private String[] weekdayHeaderLabels() {
        if (langMode == LocationStore.LANG_ENGLISH) {
            return new String[]{"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        }
        return new String[]{"रवि", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि"};
    }

    private String[] tileLabels() {
        if (langMode == LocationStore.LANG_ENGLISH) {
            return new String[]{"Wisdom", "Panchang", "Festivals"};
        }
        return new String[]{"सुविचार", "पंचांग", "व्रत/पर्व"};
    }

    private void applyTextScale() {
        float s = LocationStore.textScaleForLevel(textSizeLevel);
        if (topGregorianDate != null) topGregorianDate.setTextSize(24f * s);
        if (topHinduSubtitle != null) topHinduSubtitle.setTextSize(15f * s);
        if (calMonthLabel != null) calMonthLabel.setTextSize(14f * s);
        if (panDateTitle != null) panDateTitle.setTextSize(16f * s);
        if (panSunMoonBadges != null) panSunMoonBadges.setTextSize(12f * s);
        if (limbInsightBar != null) limbInsightBar.setTextSize(12f * s);
        if (extrasDetailBar != null) extrasDetailBar.setTextSize(12f * s);
        for (int i = 0; i < 6; i++) {
            if (limbRowLabels[i] != null) limbRowLabels[i].setTextSize(10f * s);
            if (limbRowMain[i] != null) limbRowMain[i].setTextSize(13f * s);
            if (limbRowSub[i] != null) limbRowSub[i].setTextSize(10f * s);
        }
    }

    private void applyLanguageMode() {
        if (btnTodayPin != null) btnTodayPin.setText(todayPillLabel());
        if (btnExtrasToggle != null) btnExtrasToggle.setText(extrasButtonLabel());
        String[] wk = weekdayHeaderLabels();
        for (int i = 0; i < 7; i++) {
            if (wkHeaders[i] != null) wkHeaders[i].setText(wk[i]);
        }
        String[] tl = tileLabels();
        for (int i = 0; i < 3; i++) {
            if (squareTiles[i] != null) squareTiles[i].setLabel(tl[i]);
        }
        if (btnSettingsGear != null) btnSettingsGear.setLanguageMode(langMode);
        if (btnLeftChevron != null) btnLeftChevron.setLanguageMode(langMode);
        if (btnRightChevron != null) btnRightChevron.setLanguageMode(langMode);
        if (wisShuffleBtn != null) wisShuffleBtn.setLanguageMode(langMode);
        if (wisCloseBtn != null) wisCloseBtn.setLanguageMode(langMode);
        if (panCloseBtn != null) panCloseBtn.setLanguageMode(langMode);
        if (vratCloseBtn != null) vratCloseBtn.setLanguageMode(langMode);
        for (LunarDayCellView orb : moonCells) {
            if (orb != null) orb.setLanguageMode(langMode);
        }
        rebuildCalendarAndHeader();
        if (activeModal != MODAL_NONE) refreshActiveModal();
    }

    @Override
    protected void onDetachedFromWindow() {
        renderGeneration.incrementAndGet();
        monthCalcExecutor.shutdownNow();
        super.onDetachedFromWindow();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
