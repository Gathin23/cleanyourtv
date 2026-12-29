package com.gathin.tvhome;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;

import android.net.Uri;
import android.os.*;
import android.text.*;
import java.util.*;

final class HomePreviews {
    static final class Pick {
        String pkg,title,link,source,poster;
        boolean priority;
        long id;
        int color;
        volatile Drawable art;

        boolean requested;

        Pick(String p,String t,String u,String s,int c){pkg=p;title=t;link=u;source=s;color=c;}
        void open(Context ctx){
            try{
                Intent raw=Intent.parseUri(link,Intent.URI_INTENT_SCHEME);
                Uri uri=raw.getData();
                if(uri!=null && !"file".equals(uri.getScheme()) && !"content".equals(uri.getScheme())){
                    ctx.startActivity(new Intent(Intent.ACTION_VIEW,uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
            }catch(Exception ignored){}
            Intent i=ctx.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
            if(i!=null)try{ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException ignored){}
        }
    }
    static final String ADDON = "io.github.jain05vaibhav.previewrows";
    static boolean available(Context context) {
        android.content.pm.PackageManager pm = context.getPackageManager();
        android.content.pm.ProviderInfo provider = pm.resolveContentProvider(ADDON + ".home", 0);
        return provider != null && ADDON.equals(provider.packageName)
                && pm.checkSignatures(context.getPackageName(), ADDON)
                == android.content.pm.PackageManager.SIGNATURE_MATCH;
    }

    static List<Pick> read(Context context, int size) {
        List<Pick> result = new ArrayList<>();
        if (!available(context)) return result;
        android.content.pm.PackageManager pm = context.getPackageManager();
        Map<String, String> labels = new HashMap<>();
        Intent apps = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (android.content.pm.ResolveInfo info : pm.queryIntentActivities(apps, 0)) {
            if (info.activityInfo.exported) labels.put(info.activityInfo.packageName, info.loadLabel(pm).toString());
        }
        Map<String, Integer> counts = new HashMap<>();
        Uri uri = Uri.parse("content://" + ADDON + ".home/rows");
        try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String pkg = cursor.getString(0);
                int count = counts.getOrDefault(pkg, 0);
                if (!labels.containsKey(pkg) || count >= size) continue;
                counts.put(pkg, count + 1);
                int color = Color.HSVToColor(new float[]{Math.floorMod(pkg.hashCode(), 360), .62f, .55f});
                Pick pick = new Pick(pkg, cursor.getString(1), cursor.getString(2), labels.get(pkg), color);
                pick.poster = cursor.getString(3);
                pick.priority = cursor.getInt(4) != 0;
                pick.id = cursor.getLong(5);
                result.add(pick);
            }
        }
        return result;
    }

    private static final java.util.concurrent.ExecutorService images =
            java.util.concurrent.Executors.newFixedThreadPool(2);

    static void bind(android.widget.ImageView view, Pick pick) {
        if (pick.art != null) { view.setImageDrawable(pick.art); return; }
        if (pick.requested) return;
        pick.requested = true;
        Context context = view.getContext().getApplicationContext();
        images.execute(() -> {
            Drawable image = poster(context, pick);
            if (image == null) {
                try {
                    image = context.getPackageManager().getApplicationBanner(pick.pkg);
                } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
                    // The publisher disappeared after discovery.
                }
            }
            Drawable display = image == null ? render(context, pick) : image;
            view.post(() -> {
                pick.art = display;
                if (view.getTag() == pick) view.setImageDrawable(display);
            });
        });
    }

    private static Drawable poster(Context ctx, Pick p) {
        if (p.poster == null || p.poster.isEmpty()) return null;
        Bitmap image;
        try {
            Uri uri = Uri.parse(p.poster);
            if ("content".equals(uri.getScheme())) {
                android.content.pm.ProviderInfo source = ctx.getPackageManager().resolveContentProvider(uri.getAuthority(), 0);
                if (source == null || !p.pkg.equals(source.packageName)) return null;
            } else if (!"android.resource".equals(uri.getScheme()) || !p.pkg.equals(uri.getAuthority())) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (java.io.InputStream stream = ctx.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(stream, null, opts);
            }
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null;
            opts.inJustDecodeBounds = false;
            while (Math.max(opts.outWidth, opts.outHeight) / Math.max(1, opts.inSampleSize) > 768)
                opts.inSampleSize = 2 * Math.max(1, opts.inSampleSize);
            try (java.io.InputStream stream = ctx.getContentResolver().openInputStream(uri)) {
                image = BitmapFactory.decodeStream(stream, null, opts);
            }
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError missing) {
            return null;
        }
        if(image==null)return null;
        Bitmap out=Bitmap.createBitmap(384,216,Bitmap.Config.RGB_565);
        Canvas canvas=new Canvas(out);
        Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        float aspect=(float)image.getWidth()/image.getHeight();
        if(aspect<1.23f){
            float w=Math.min(189,216*aspect);
            pen.setShader(new LinearGradient(w,210,384,0,0xff0b1220,p.color,Shader.TileMode.CLAMP));
            canvas.drawPaint(pen);pen.setShader(null);
            canvas.drawBitmap(image,null,new RectF(0,0,w,216),pen);
            pen.setColor(Color.WHITE);pen.setTextSize(19);pen.setTypeface(Typeface.DEFAULT_BOLD);
            canvas.drawText(p.source,w+13,36,pen);
            TextPaint t=new TextPaint(Paint.ANTI_ALIAS_FLAG);t.setColor(Color.WHITE);t.setTextSize(27);t.setTypeface(Typeface.DEFAULT_BOLD);
            StaticLayout layout=StaticLayout.Builder.obtain(p.title,0,p.title.length(),t,(int)(360-w)).setEllipsize(TextUtils.TruncateAt.END).setMaxLines(4).setIncludePad(false).build();
            canvas.translate(w+13,193-layout.getHeight());layout.draw(canvas);
        }else{
            float scale=Math.max(384f/image.getWidth(),216f/image.getHeight());
            float dx=(384-scale*image.getWidth())/2,dy=(216-scale*image.getHeight())/2;
            canvas.drawBitmap(image,null,new RectF(dx,dy,384-dx,216-dy),pen);
            pen.setColor(0xde07101d);pen.setTextSize(18);pen.setTypeface(Typeface.DEFAULT_BOLD);
            canvas.drawRoundRect(10,10,30+pen.measureText(p.source),40,8,8,pen);
            pen.setColor(Color.WHITE);canvas.drawText(p.source,20,31,pen);
        }
        image.recycle();
        return new BitmapDrawable(ctx.getResources(),out);
    }
    static Drawable render(Context ctx,Pick p){
        Bitmap b=Bitmap.createBitmap(384,216,Bitmap.Config.RGB_565);
        Canvas c=new Canvas(b);Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setShader(new LinearGradient(0,215,374,0,0xff0b1523,p.color,Shader.TileMode.CLAMP));
        c.drawPaint(pen);pen.setShader(null);pen.setColor(0x1affffff);
        c.drawCircle(350,4,91,pen);c.drawCircle(378,14,66,pen);
        pen.setColor(0xffffffff);pen.setTextSize(23);pen.setLetterSpacing(.08f);pen.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(p.source,24,41,pen);
        Path play=new Path();play.moveTo(338,24);play.lineTo(338,47);play.lineTo(358,35);play.close();c.drawPath(play,pen);
        TextPaint title=new TextPaint(Paint.ANTI_ALIAS_FLAG);title.setColor(Color.WHITE);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setTextSize(p.title.length()>36?30:p.title.length()>18?36:40);
        StaticLayout layout=StaticLayout.Builder.obtain(p.title,0,p.title.length(),title,338).setEllipsize(TextUtils.TruncateAt.END).setMaxLines(3).setIncludePad(false).build();
        c.translate(23,194-layout.getHeight());layout.draw(c);
        return new BitmapDrawable(ctx.getResources(),b);
    }
}
