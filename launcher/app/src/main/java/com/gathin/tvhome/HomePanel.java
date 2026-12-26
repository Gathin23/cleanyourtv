package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;

/**
 * The Islamic home screen's middle (layout-ar): five prayer cards, a verse or hadith, the days to Ramadan and the
 * line under the dock. It takes no focus and lies under the grid; MainActivity hides it when focus goes below the
 * dock. The photo behind the whole screen belongs to it too. Nothing animates but the short fade.
 */
public class HomePanel extends FrameLayout {
    private static final int SIDE = 48, GAP = 10;
    private static final int GREEN = 0xFF14704A, GREEN_EDGE = 0xFF5FD3A0, SAMPLE = 0xFFFFD27A, SOFT = 0xFFD5DEE6;
    private static final int GLASS = 0x940A121C, GLASS_EDGE = 0x24FFFFFF;

    private final float density;
    private final View[] cards = new View[5];
    private final TextView[] times = new TextView[5], notes = new TextView[5];
    private final FitText verse;
    private final TextView source, ramadanTitle, ramadanDays, ramadanWord, appName, credit;
    private final View[] samples = new View[5];
    private Prayer prayer;
    private TextView temperature, city, sample;
    private boolean asking;
    private int asked = -1;
    private ImageView photo;
    private TextView hijri;
    private Backdrop shownPhoto;
    private String photoPeriod;
    private boolean running, loading, visible = true;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            postDelayed(this, 60_000L - System.currentTimeMillis() % 60_000L + 200L);
        }
    };

    public HomePanel(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        Zones.apply();
        prayer = Prayer.saved(context);
        float width = getResources().getDisplayMetrics().widthPixels / density;
        float card = (width - 2 * SIDE - 4 * GAP) / 5f;
        for (int i = 0; i < 5; i++) {
            LinearLayout box = box(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            box.setPadding(px(14), 0, px(14), 0);
            FrameLayout head = new FrameLayout(context);
            head.addView(text(Prayer.NAMES[i], 15.5f, R.font.plex_medium, 0xFFFFFFFF), new LayoutParams(-2, -2, Gravity.RIGHT));
            head.addView(samples[i] = text("وقت تجريبي", 11f, R.font.plex_regular, SAMPLE),
                    new LayoutParams(-2, -2, Gravity.LEFT | Gravity.CENTER_VERTICAL));
            box.addView(head, new LinearLayout.LayoutParams(-1, -2));
            box.addView(times[i] = text("", 22f, R.font.plex_semibold, 0xFFFFFFFF));
            box.addView(notes[i] = text("", 13f, R.font.plex_medium, 0xFFFFFFFF));
            // Digits and the countdown have no marks below the line: no room for them, so three lines fit the card.
            times[i].setPadding(0, 0, 0, 0);
            notes[i].setPadding(0, 0, 0, 0);
            head.getChildAt(0).setPadding(0, 0, 0, 0);
            // The first card is on the right.
            place(cards[i] = box, SIDE + (4 - i) * (card + GAP), 122, card, 84);
        }
        LinearLayout text = box(Gravity.CENTER);
        text.setPadding(px(20), px(12), px(20), px(8));
        verse = new FitText(context, null);
        text.addView(verse, new LinearLayout.LayoutParams(-1, 0, 1));
        text.addView(source = text("", 13f, R.font.plex_regular, 0xFFA9E3C8));
        text.setBackground(glass(GLASS, GLASS_EDGE));
        place(text, SIDE + 171 + GAP, 216, width - 2 * SIDE - 171 - GAP, 160);

        LinearLayout ramadan = box(Gravity.CENTER);
        ramadan.addView(ramadanTitle = text("", 14.5f, R.font.plex_medium, 0xFFFFFFFF));
        ramadan.addView(ramadanDays = text("", 42f, R.font.plex_semibold, 0xFFFFFFFF));
        ramadan.addView(ramadanWord = text("", 13.5f, R.font.plex_regular, 0xFFFFFFFF));
        ramadan.addView(text("تقريبًا، حسب الرؤية", 11.5f, R.font.plex_regular, SAMPLE));
        ramadan.setBackground(glass(GLASS, GLASS_EDGE));
        place(ramadan, SIDE, 216, 171, 160);

        FrameLayout foot = new FrameLayout(context);
        foot.addView(appName = text("", 14f, R.font.plex_medium, 0xFFFFFFFF), new LayoutParams(-2, -2, Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        foot.addView(text("المزيد من التطبيقات ▾", 12.5f, R.font.plex_regular, SOFT), new LayoutParams(-2, -2, Gravity.CENTER));
        foot.addView(credit = text("", 10f, R.font.plex_regular, 0xB3FFFFFF), new LayoutParams(-2, -2, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        place(foot, SIDE, 500, width - 2 * SIDE, 26);
        nextVerse();
    }

    /** The photo's view, behind everything, and the header's lines that follow the companion's data. */
    void attach(ImageView photo, TextView hijri, TextView temperature, TextView city, TextView sample) {
        this.photo = photo;
        this.hijri = hijri;
        this.temperature = temperature;
        this.city = city;
        this.sample = sample;
        showPrayer();
        // The first picture is read here, so Home's first frame already has it.
        photoPeriod = prayer.period(Prayer.nowMinutes());
        show(Backdrop.load(getContext(), photoPeriod, "", false));
    }

    /** The parts that change only when the companion says something new. */
    private void showPrayer() {
        for (View v : samples) v.setVisibility(prayer.demo ? VISIBLE : GONE);
        if (city == null) return;
        // The space stays while the temperature is on its way, so nothing jumps.
        temperature.setVisibility(prayer.temperature == Prayer.NO_TEMPERATURE ? INVISIBLE : VISIBLE);
        if (prayer.temperature != Prayer.NO_TEMPERATURE) set(temperature, "\u200F" + Ar.digits(prayer.temperature).replace('-', '\u2212') + "°");
        set(city, prayer.city);
        sample.setVisibility(prayer.demo ? VISIBLE : GONE);
    }

    private final android.database.ContentObserver news = new android.database.ContentObserver(new android.os.Handler(android.os.Looper.getMainLooper())) {
        @Override
        public void onChange(boolean self) {
            ask();
        }
    };

    /**
     * Android also puts the TV's language back when any part of its configuration changes, with no word to an activity
     * whose own configuration stays the same: the clock turned English on an Arabic screen.
     */
    private final android.content.ComponentCallbacks language = new android.content.ComponentCallbacks() {
        @Override
        public void onConfigurationChanged(android.content.res.Configuration c) {
            post(HomePanel.this::keepLanguage);
        }

        @Override
        public void onLowMemory() {
        }
    };

    private void keepLanguage() {
        View root = getRootView().findViewById(android.R.id.content);
        if (root != null) LauncherLocale.keep(root, getResources());
    }

    private void ask() {
        if (asking) return;
        asking = true;
        Context app = getContext().getApplicationContext();
        new Thread(() -> {
            Prayer p = Prayer.ask(app);
            post(() -> {
                asking = false;
                if (!p.demo || prayer.demo) prayer = p;   // no answer: today's times stay
                showPrayer();
                refresh();
            });
        }, "prayer-times").start();
    }

    Prayer prayer() {
        return prayer;
    }

    /** Home comes on screen: another verse, and the minute's texts from now on. */
    void start() {
        if (running) return;
        running = true;
        asked = -1;
        getContext().getApplicationContext().registerComponentCallbacks(language);
        try {
            getContext().getContentResolver().registerContentObserver(android.net.Uri.parse(Prayer.DATA), true, news);
        } catch (SecurityException e) {   // no companion on this TV
            android.util.Log.w("TvHome.Prayer", "no companion to follow");
        }
        nextVerse();
        removeCallbacks(tick);
        tick.run();
    }

    void stop() {
        running = false;
        getContext().getApplicationContext().unregisterComponentCallbacks(language);
        getContext().getContentResolver().unregisterContentObserver(news);
        removeCallbacks(tick);
        photoPeriod = null;   // the next return shows another picture
    }

    private void nextVerse() {
        Verses.Verse v = Verses.next(getContext());
        if (v != null) showVerse(v);
    }

    void showVerse(Verses.Verse v) {
        verse.show(v, 38f, 18f);
        source.setText(v.source);
    }

    FitText verseView() {
        return verse;
    }

    void refresh() {
        keepLanguage();
        Zones.apply();
        int now = Prayer.nowMinutes(), next = prayer.next(now);
        // On the way in, every quarter of an hour (the weather) and at midnight (the new day).
        if (running && now / 15 != asked) {
            asked = now / 15;
            ask();
        }
        for (int i = 0; i < 5; i++) {
            boolean on = i == next;
            set(times[i], Ar.time(prayer.shown(i, now)));
            set(notes[i], on ? Ar.remaining(prayer.minutesToNext(now)) : "");
            notes[i].setVisibility(on ? VISIBLE : GONE);
            if (cards[i].getTag() == null || (Boolean) cards[i].getTag() != on) {
                cards[i].setTag(on);
                cards[i].setBackground(on ? glass(GREEN, GREEN_EDGE) : glass(GLASS, GLASS_EDGE));
            }
        }
        LocalDate today = LocalDate.now();
        int adjust = hijriAdjust(getContext()), days = Ar.daysToRamadan(today, adjust);
        if (hijri != null) set(hijri, Ar.hijri(today, adjust));
        set(ramadanTitle, days > 0 ? "باقٍ على رمضان" : "رمضان مبارك");
        set(ramadanDays, days > 0 ? Ar.digits(days) : Ar.digits(1 - days));
        set(ramadanWord, days > 0 ? Ar.dayWord(days) : "من رمضان");
        String period = prayer.period(now);
        if (photo != null && !loading && !period.equals(photoPeriod)) loadPhoto(period);
    }

    private void loadPhoto(String period) {
        loading = true;
        photoPeriod = period;
        String previous = shownPhoto == null ? "" : shownPhoto.name;
        Context app = getContext().getApplicationContext();
        new Thread(() -> {
            Backdrop b = Backdrop.load(app, period, previous, false);
            post(() -> {
                loading = false;
                show(b);
            });
        }, "backdrop").start();
    }

    private void show(Backdrop b) {
        if (b == null) return;
        shownPhoto = b;
        photo.setImageBitmap(b.picture);
        credit.setText("الصورة: " + b.credit);
    }

    /** The focused dock app's name, on the line under the dock. */
    void setApp(String name) {
        set(appName, name);
        setShown(true);
    }

    void setShown(boolean shown) {
        if (visible == shown) return;
        visible = shown;
        animate().cancel();
        animate().alpha(shown ? 1f : 0f).setDuration(shown ? 200 : 120).start();
    }

    @Override
    public boolean hasOverlappingRendering() {
        return false;   // fades without a full-screen offscreen buffer
    }

    // ---- the Hijri correction ----------------------------------------------------------------------

    static int hijriAdjust(Context ctx) {
        return prefs(ctx).getInt("hijri_adjust", 0);
    }

    static void adjustHijri(Context ctx, int by) {
        prefs(ctx).edit().putInt("hijri_adjust", Math.max(-3, Math.min(3, hijriAdjust(ctx) + by))).apply();
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("islamic_home", Context.MODE_PRIVATE);
    }

    // ---- views -------------------------------------------------------------------------------------

    private int px(float dp) {
        return Math.round(dp * density);
    }

    private void place(View v, float left, float top, float width, float height) {
        LayoutParams lp = new LayoutParams(px(width), px(height), Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = px(left);
        lp.topMargin = px(top);
        addView(v, lp);
    }

    private LinearLayout box(int gravity) {
        LinearLayout l = new LinearLayout(getContext());
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(gravity);
        return l;
    }

    private GradientDrawable glass(int fill, int edge) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setStroke(px(0.75f), edge);
        d.setCornerRadius(px(14));
        return d;
    }

    private TextView text(String s, float size, int font, int color) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTypeface(getResources().getFont(font));
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        // Marks under the last letter (باقٍ) reach below the line and would be cut at the view's edge.
        t.setPadding(0, 0, 0, px(3));
        t.setTranslationY(px(1));
        t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    private static void set(TextView v, String s) {
        if (!s.contentEquals(v.getText())) v.setText(s);
    }
}
