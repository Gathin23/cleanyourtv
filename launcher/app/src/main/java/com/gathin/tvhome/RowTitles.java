package com.gathin.tvhome;
import android.graphics.*;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
final class RowTitles extends RecyclerView.ItemDecoration {
    private final int columns;
    private final float dp;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    RowTitles(int cols,float density){
        columns=cols;dp=density;
        paint.setTextSize(18*dp);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setColor(0xfff1f4fa);
    }
    @Override public void getItemOffsets(Rect r, View child, RecyclerView list, RecyclerView.State state){
        int pos=list.getChildAdapterPosition(child);
        if(pos>=0 && ((AppAdapter)list.getAdapter()).heading(pos-pos%columns)!=null)r.top=Math.round(30*dp);
    }
    @Override public void onDraw(Canvas c, RecyclerView list, RecyclerView.State state){
        AppAdapter a=(AppAdapter)list.getAdapter();
        for(int n=0;n<list.getChildCount();n++){
            View v=list.getChildAt(n);
            int pos=list.getChildAdapterPosition(v);
            String label=a == null ? null : a.heading(pos);
            if(label!=null)c.drawText(label,v.getLeft()+12*dp,v.getTop()-(pos==0?12:3)*dp,paint);
        }
    }
}
