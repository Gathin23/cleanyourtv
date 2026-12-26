package com.gathin.tvhome.prayer;

import android.content.Context;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.util.function.Predicate;

/** The two things drawn over other apps. */
final class Screens {
    private Screens() {
    }

    static View strip(Context c, int prayer, int minutes, long time) {
        LinearLayout row = new LinearLayout(c);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.px(c, 22), Ui.px(c, 10), Ui.px(c, 22), Ui.px(c, 9));
        row.setBackground(Ui.box(c, 0xF214704A, Ui.GREEN_EDGE, 26));
        TextView name = Ui.text(c, "أذان " + Times.NAMES[prayer] + " " + Ar.remaining(minutes), 19, R.font.plex_semibold, Ui.WHITE);
        TextView at = Ui.text(c, clock(time), 19, R.font.plex_medium, 0xFFD6F5E6);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
        gap.setMarginStart(Ui.px(c, 20));
        row.addView(name);
        row.addView(at, gap);
        return row;
    }

    static View adhan(Context c, int prayer, long time, String city, boolean test, Predicate<KeyEvent> keys) {
        FrameLayout root = new FrameLayout(c) {
            @Override
            public boolean dispatchKeyEvent(KeyEvent e) {
                return keys.test(e);
            }
        };
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        root.setBackgroundColor(0xFF0A121C);
        ImageView photo = new ImageView(c);
        photo.setImageResource(R.drawable.mosque);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setColorFilter(0x8C000000);
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.addView(centre(Ui.text(c, test ? "تجربة الأذان" : "حان الآن وقت صلاة", 26, R.font.plex_medium, 0xFFA9E3C8)));
        col.addView(centre(Ui.text(c, Times.NAMES[prayer], 84, R.font.plex_semibold, Ui.WHITE)));
        col.addView(centre(Ui.text(c, clock(time), 44, R.font.plex_medium, Ui.WHITE)));
        col.addView(centre(Ui.text(c, city, 20, R.font.plex_regular, Ui.SOFT)));
        root.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        FrameLayout.LayoutParams foot = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        foot.bottomMargin = Ui.px(c, 36);
        root.addView(Ui.text(c, "أي زر يوقف الأذان، وزر التشغيل يوقفه مؤقتًا", 16, R.font.plex_regular, Ui.SOFT), foot);
        FrameLayout.LayoutParams credit = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.LEFT);
        credit.leftMargin = Ui.px(c, 48);
        credit.bottomMargin = Ui.px(c, 14);
        root.addView(Ui.text(c, "الصورة: rawpixel · CC0", 10, R.font.plex_regular, 0xB3FFFFFF), credit);
        return root;
    }

    /** Big letters reach past their measured width and line: room for them on every side. */
    private static TextView centre(TextView t) {
        int room = Math.round(t.getTextSize() / 6);
        t.setPadding(room, room / 3, room, room);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    /** ٥:١٦ ص */
    static String clock(long time) {
        Instant at = Instant.ofEpochMilli(time);
        return clock(Zones.minutes(at, Zones.today(at)));
    }

    static String clock(int minutes) {
        return Ar.time(minutes) + (minutes % 1440 < 720 ? " ص" : " م");
    }
}
