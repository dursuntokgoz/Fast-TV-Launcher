package com.dursun.atvlauncher;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Custom dark translucent TV modal dialog replacing stock Android AlertDialog.
 */
public final class TvDialogHelper {

    public interface OnItemSelected {
        void onSelect(int index);
    }

    public interface OnTextSubmitted {
        void onSubmit(String text);
    }

    private TvDialogHelper() {}

    public static void showListDialog(
            Context ctx,
            String title,
            String subtitle,
            List<String> items,
            final OnItemSelected callback) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(22 * density);
        int padV = Math.round(20 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xF215171C);
        panelBg.setCornerRadius(Math.round(16 * density));
        panelBg.setStroke(Math.round(1 * density), 0x2AFFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF4F4F5);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        container.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(ctx);
            subView.setText(subtitle);
            subView.setTextColor(0xFF9CA3AF);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Math.round(3 * density);
            subView.setLayoutParams(sp);
            container.addView(subView);
        }

        View divider = new View(ctx);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, Math.round(1 * density)));
        dp.topMargin = Math.round(14 * density);
        dp.bottomMargin = Math.round(10 * density);
        divider.setLayoutParams(dp);
        divider.setBackgroundColor(0x1EFFFFFF);
        container.addView(divider);

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout listLayout = new LinearLayout(ctx);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listLayout);

        View firstFocus = null;
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            final TextView row = new TextView(ctx);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = Math.round(3 * density);
            rp.bottomMargin = Math.round(3 * density);
            row.setLayoutParams(rp);
            row.setText(items.get(i));
            row.setTextColor(0xFFD4D4D8);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            row.setPadding(
                    Math.round(16 * density),
                    Math.round(12 * density),
                    Math.round(16 * density),
                    Math.round(12 * density));
            row.setFocusable(true);
            row.setFocusableInTouchMode(false);
            row.setClickable(true);

            final GradientDrawable normalBg = new GradientDrawable();
            normalBg.setColor(Color.TRANSPARENT);
            normalBg.setCornerRadius(Math.round(10 * density));

            final GradientDrawable focusBg = new GradientDrawable();
            focusBg.setColor(0xFFF4F4F5);
            focusBg.setCornerRadius(Math.round(10 * density));

            row.setBackground(normalBg);
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    row.setBackground(hasFocus ? focusBg : normalBg);
                    row.setTextColor(hasFocus ? 0xFF09090B : 0xFFD4D4D8);
                    row.setTypeface(hasFocus
                            ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
                            : Typeface.DEFAULT);
                }
            });

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    callback.onSelect(index);
                }
            });

            if (firstFocus == null) {
                firstFocus = row;
            }
            listLayout.addView(row);
        }

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        scroll.setLayoutParams(scrollParams);
        container.addView(scroll);

        dialog.setContentView(container);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(360 * density);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.65f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        if (firstFocus != null) {
            firstFocus.requestFocus();
        }
    }

    public static void showInputDialog(
            Context ctx,
            String title,
            String hint,
            final OnTextSubmitted callback) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(22 * density);
        int padV = Math.round(20 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setColor(0xF215171C);
        panelBg.setCornerRadius(Math.round(16 * density));
        panelBg.setStroke(Math.round(1 * density), 0x2AFFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF4F4F5);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        container.addView(titleView);

        final EditText input = new EditText(ctx);
        input.setHint(hint);
        input.setHintTextColor(0xFF71717A);
        input.setTextColor(Color.WHITE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setSingleLine(true);
        int pad = Math.round(12 * density);
        input.setPadding(pad, pad, pad, pad);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(0x22FFFFFF);
        inputBg.setCornerRadius(Math.round(10 * density));
        inputBg.setStroke(Math.max(1, Math.round(1 * density)), 0x38FFFFFF);
        input.setBackground(inputBg);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.topMargin = Math.round(14 * density);
        ip.bottomMargin = Math.round(14 * density);
        input.setLayoutParams(ip);
        container.addView(input);

        final TextView okBtn = new TextView(ctx);
        okBtn.setText("Ara ve Kaydet");
        okBtn.setGravity(Gravity.CENTER);
        okBtn.setTextColor(0xFF09090B);
        okBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        okBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        okBtn.setPadding(Math.round(16 * density), Math.round(11 * density),
                Math.round(16 * density), Math.round(11 * density));
        GradientDrawable okBg = new GradientDrawable();
        okBg.setColor(0xFFF4F4F5);
        okBg.setCornerRadius(Math.round(10 * density));
        okBtn.setBackground(okBg);
        okBtn.setFocusable(true);
        okBtn.setClickable(true);
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String q = input.getText() != null ? input.getText().toString().trim() : "";
                dialog.dismiss();
                if (!q.isEmpty()) {
                    callback.onSubmit(q);
                }
            }
        });
        container.addView(okBtn);

        dialog.setContentView(container);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(360 * density);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.65f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        input.requestFocus();
    }
}
