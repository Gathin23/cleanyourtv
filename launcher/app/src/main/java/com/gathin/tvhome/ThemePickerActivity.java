package com.gathin.tvhome;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Launcher settings' Theme row: the stored themes as cards with their screenshot, the focused one's description
 * below them. OK switches to it and answers RESULT_OK.
 */
public final class ThemePickerActivity extends Activity {
    private static final int CARD_WIDTH_DP = 264;
    private static final int PREVIEW_HEIGHT_DP = 148;

    private TextView title;
    private TextView about;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        List<String> names = ThemeLibrary.names(this);
        if (names.isEmpty()) {
            Toast.makeText(this, R.string.theme_empty, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        String current = ThemeLibrary.current(this);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(0xFF101419);
        page.setPadding(0, dp(30), 0, dp(24));

        TextView heading = text(getString(R.string.theme_label), 34, 0xFFFFFFFF);
        heading.setPadding(dp(72), 0, dp(72), 0);
        page.addView(heading);
        TextView hint = text(getString(R.string.theme_hint), 16, 0xFFACB8C1);
        hint.setPadding(dp(72), dp(6), dp(72), dp(16));
        page.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(72), dp(14), dp(72), dp(14));
        row.setClipToPadding(false);
        row.setClipChildren(false);
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.setHorizontalScrollBarEnabled(false);
        // The fade doubles as the margin HorizontalScrollView keeps between the focused card and the screen edge.
        scroller.setHorizontalFadingEdgeEnabled(true);
        scroller.setFadingEdgeLength(dp(72));
        scroller.setClipChildren(false);
        scroller.addView(row);
        page.addView(scroller);

        title = text("", 26, 0xFFFFFFFF);
        title.setPadding(dp(72), dp(16), dp(72), dp(6));
        page.addView(title);
        about = text("", 17, 0xFFACB8C1);
        about.setLineSpacing(0, 1.2f);
        about.setMaxLines(3);
        about.setEllipsize(android.text.TextUtils.TruncateAt.END);
        about.setPadding(dp(72), 0, dp(72), 0);
        page.addView(about);

        View first = null;
        for (String name : names) {
            View card = card(name, name.equals(current));
            row.addView(card);
            if (first == null || name.equals(current)) first = card;
        }
        setContentView(page);
        first.requestFocus();
    }

    private View card(String name, boolean current) {
        File dir = new File(new File(Config.dir(this), ThemeFiles.LIBRARY), name);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.settings_choice_bg);
        card.setPadding(dp(8), dp(8), dp(8), dp(10));
        card.setFocusable(true);
        card.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(CARD_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(20));
        card.setLayoutParams(lp);

        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackgroundColor(0xFF1B2128);
        Bitmap shot = preview(new File(dir, ThemeFiles.PREVIEW));
        if (shot != null) preview.setImageBitmap(shot);
        preview.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(10));
            }
        });
        preview.setClipToOutline(true);
        card.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(PREVIEW_HEIGHT_DP)));

        TextView label = text(current ? getString(R.string.theme_current, name) : name, 18, 0xFFFFFFFF);
        label.setPadding(dp(4), dp(10), dp(4), 0);
        card.addView(label);

        String description = read(new File(dir, ThemeFiles.ABOUT));
        card.setOnFocusChangeListener((v, focused) -> {
            v.animate().scaleX(focused ? 1.06f : 1f).scaleY(focused ? 1.06f : 1f).setDuration(140).start();
            if (focused) {
                title.setText(name);
                about.setText(description);
            }
        });
        card.setOnClickListener(v -> {
            if (!ThemeLibrary.apply(this, name)) {
                Toast.makeText(this, R.string.theme_failed, Toast.LENGTH_LONG).show();
                return;
            }
            setResult(RESULT_OK);
            finish();
        });
        return card;
    }

    /** About a quarter of the screenshot's size, enough for a card and cheap on a 1 GB TV. */
    private static Bitmap preview(File file) {
        if (!file.isFile()) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 4;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    private static String read(File file) {
        try {
            return file.isFile() ? new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim() : "";
        } catch (IOException e) {
            return "";
        }
    }

    private TextView text(String value, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.START);
        return t;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
