package com.gathin.tvhome;

import android.content.Context;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.time.LocalDate;

/** The Arabic screensaver's own parts: a large verse that changes every five minutes, the Hijri date, the next prayer and a dark photo. */
final class SaverText {
    private static final int VERSE_MINUTES = 5;
    private final Context ctx;
    private final FitText verse;
    private final TextView source, hijri, next, credit;
    private final ImageView photo;
    private Prayer prayer;
    private int minutes;
    private long today = LocalDate.now().toEpochDay();
    private boolean due = true, stopped;
    private String period, picture = "";

    SaverText(View root, ImageView photo) {
        ctx = root.getContext();
        this.photo = photo;
        Zones.apply();
        prayer = Prayer.saved(ctx);
        verse = root.findViewById(R.id.saverVerse);
        source = root.findViewById(R.id.saverSource);
        hijri = root.findViewById(R.id.saverHijri);
        next = root.findViewById(R.id.saverPrayer);
        credit = root.findViewById(R.id.saverCredit);
    }

    void start() {
        stopped = false;
        refresh();
    }

    void stop() {
        stopped = true;
    }

    void minute() {
        if (++minutes % VERSE_MINUTES == 0) due = true;
        refresh();
    }

    /** The scene is faded out: the moment to change the verse. */
    void placed() {
        if (!due) return;
        due = false;
        Verses.Verse v = Verses.next(ctx);
        if (v != null) showVerse(v);
    }

    void showVerse(Verses.Verse v) {
        verse.show(v, 44f, 18f);
        source.setText(v.source);
    }

    private void refresh() {
        Zones.apply();
        if (today != LocalDate.now().toEpochDay()) prayer = Prayer.saved(ctx);
        today = LocalDate.now().toEpochDay();
        int now = Prayer.nowMinutes(), i = prayer.next(now);
        next.setText(Prayer.NAMES[i] + " " + Ar.time(prayer.shown(i, now)) + " · " + Ar.remaining(prayer.minutesToNext(now))
                + (prayer.demo ? " (تجريبي)" : ""));
        hijri.setText(Ar.hijri(LocalDate.now(), HomePanel.hijriAdjust(ctx)));
        String p = prayer.period(now);
        if (p.equals(period)) return;
        period = p;
        Context app = ctx.getApplicationContext();
        String previous = picture;
        new Thread(() -> {
            Backdrop b = Backdrop.load(app, p, previous, true);
            photo.post(() -> {
                if (b == null || stopped) return;
                picture = b.name;
                photo.setBackground(null);
                photo.setImageBitmap(b.picture);
                credit.setText("الصورة: " + b.credit);
            });
        }, "saver-photo").start();
    }
}
