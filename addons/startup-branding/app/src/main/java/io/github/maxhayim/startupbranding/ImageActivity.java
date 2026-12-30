package io.github.maxhayim.startupbranding;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The picture: which one, how it's scaled and where it sits, with a live 16:9 preview beside the rows. Pictures
 * come from the TV's file picker, where it has a real one, or from a computer with push-image.sh.
 */
public class ImageActivity extends Activity {
    private static final int PICK = 1;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Page page;
    private WelcomeView preview;
    private String shownImage;
    private Bitmap shownBitmap;
    private int cacheGen;
    private int previewW = 640, previewH = 360;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        page = new Page(this, getString(R.string.custom_image), true);
        page.subtitle.setText(R.string.image_subtitle);
        TextView label = new TextView(this);
        label.setText(R.string.preview);
        label.setTextSize(14);
        label.setTextColor(0xFF8B949E);
        label.setPadding(0, 0, 0, page.px(8));
        page.side.addView(label);
        FrameLayout box = new FrameLayout(this);
        preview = new WelcomeView(this);
        box.addView(preview, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        page.side.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, page.px(1)));
        // 16:9 at the side panel's width, once it is known.
        box.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = w * 9 / 16;
            if (w > 0 && v.getLayoutParams().height != h) {
                previewW = w;
                previewH = h;
                v.getLayoutParams().height = h;
                v.post(v::requestLayout);
            }
        });
        TextView hint = new TextView(this);
        hint.setText(getString(R.string.from_computer, "TV_HOST=<tv ip> addons/startup-branding/push-image.sh picture.png"));
        hint.setTextSize(13);
        hint.setTextColor(0xFF8B949E);
        hint.setPadding(0, page.px(14), 0, 0);
        page.side.addView(hint);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build(page.focused());
    }

    private void build(int focus) {
        page.rows.removeAllViews();
        Look l = Prefs.load(this);
        List<String> pictures = Images.list(this);
        if (!l.image.isEmpty() && !pictures.contains(l.image)) {
            // The file went away: say None rather than a name that no longer shows.
            l.image = "";
            Prefs.save(this, l);
        }

        page.add(getString(R.string.picture), pictures.isEmpty() ? getString(R.string.picture_none_yet)
                        : getResources().getQuantityString(R.plurals.picture_next, pictures.size(), pictures.size()),
                pictures.isEmpty() ? null : () -> change(x -> {
                    int i = pictures.indexOf(x.image);
                    x.image = i + 1 < pictures.size() ? pictures.get(i + 1) : "";
                }))
                .setValue(l.image.isEmpty() ? getString(R.string.no_image) : l.image);
        Intent pick = Images.picker(this);
        page.add(getString(R.string.choose_file),
                getString(pick != null ? R.string.choose_file_detail : R.string.no_picker_detail),
                pick == null ? null : () -> {
                    try {
                        startActivityForResult(pick, PICK);
                    } catch (ActivityNotFoundException | SecurityException e) {
                        page.subtitle.setText(R.string.picker_failed);
                    }
                })
                .setValue(pick != null ? "" : getString(R.string.unavailable));
        page.add(getString(R.string.scaling), getString(scaleDetail(l.scale)), () -> change(x -> x.scale = Look.next(Look.Scale.values(), x.scale)))
                .setValue(getString(Look.SCALE_NAMES[l.scale.ordinal()]));
        page.add(getString(R.string.position), getString(R.string.position_detail),
                () -> change(x -> x.align = Look.next(Look.Align.values(), x.align)))
                .setValue(getString(Look.ALIGN_NAMES[l.align.ordinal()]));
        page.add(getString(R.string.full_preview), getString(R.string.full_preview_detail),
                () -> startActivity(new Intent(this, WelcomeActivity.class).putExtra(WelcomeActivity.EXTRA_PREVIEW, true)));
        page.focus(focus);
        showPreview(l);
    }

    private static int scaleDetail(Look.Scale s) {
        switch (s) {
            case FILL: return R.string.scale_fill_detail;
            case STRETCH: return R.string.scale_stretch_detail;
            case ORIGINAL: return R.string.scale_original_detail;
            default: return R.string.scale_fit_detail;
        }
    }

    private void showPreview(Look l) {
        if (l.image.equals(shownImage)) {
            preview.show(l, shownBitmap);
            return;
        }
        shownImage = l.image;
        shownBitmap = null;
        preview.show(l, null);
        if (l.image.isEmpty()) return;
        String name = l.image;
        int w = previewW, h = previewH, gen = cacheGen;
        new Thread(() -> {
            Bitmap b = Images.load(this, name, w * 2, h * 2);
            main.post(() -> {
                if (gen == cacheGen && name.equals(shownImage)) {
                    shownBitmap = b;
                    preview.show(Prefs.load(this), b);
                }
            });
        }, "preview-image").start();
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Uri uri = data == null ? null : data.getData();
        if (requestCode != PICK || resultCode != RESULT_OK || uri == null) return;
        String name = Images.copyIn(this, uri);
        if (name == null) {
            page.subtitle.setText(R.string.bad_file);
            return;
        }
        // The file on disk may have changed under the same name: drop the cached preview and any decode in flight.
        shownImage = null;
        shownBitmap = null;
        cacheGen++;
        change(x -> x.image = name);
    }
}
