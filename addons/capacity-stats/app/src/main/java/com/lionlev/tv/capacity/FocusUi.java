package com.lionlev.tv.capacity;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.widget.Button;

/** Explicit remote-control focus, independent of the TV's default theme. */
final class FocusUi {
    static void button(Button button) {
        if (button == null) return;
        button.setBackgroundResource(R.drawable.option_focus);
        button.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF0B1117, 0xFFE6EDF3}));
    }
    static void show(AlertDialog dialog) {
        dialog.show();
        button(dialog.getButton(AlertDialog.BUTTON_POSITIVE));
        button(dialog.getButton(AlertDialog.BUTTON_NEGATIVE));
        button(dialog.getButton(AlertDialog.BUTTON_NEUTRAL));
        if (dialog.getListView() != null) {
            dialog.getListView().setSelector(R.drawable.list_focus);
            dialog.getListView().setDrawSelectorOnTop(true);
        }
    }
}
