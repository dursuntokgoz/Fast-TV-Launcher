package com.dursun.atvlauncher;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Floating smoked-glass TV modal dialogs matching SettingsDrawer visual language and font scaling.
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
        final UiPreferences uiPrefs = new UiPreferences(ctx);
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(22 * density);
        int padV = Math.round(20 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF7161F30, 0xF80B101A});
        panelBg.setCornerRadius(Math.round(22 * density));
        panelBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x34FFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF8FAFC);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(18.5f, 1.15f));
        titleView.setTypeface(UiFonts.MEDIUM);
        container.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(ctx);
            subView.setText(subtitle);
            subView.setTextColor(0xFF9BAAC0);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Math.round(3 * density);
            subView.setLayoutParams(sp);
            container.addView(subView);
        }

        View divider = new View(ctx);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(1 * density)));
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
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = Math.round(3 * density);
            rp.bottomMargin = Math.round(3 * density);
            row.setLayoutParams(rp);
            row.setText(items.get(i));
            row.setTextColor(0xFFD0D8E6);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14.5f, 1.15f));
            row.setPadding(
                    Math.round(16 * density), Math.round(11 * density),
                    Math.round(16 * density), Math.round(11 * density));
            row.setFocusable(true);
            row.setFocusableInTouchMode(false);
            row.setClickable(true);
            row.setDefaultFocusHighlightEnabled(false);

            final GradientDrawable normalBg = new GradientDrawable();
            normalBg.setColor(0x12FFFFFF);
            normalBg.setCornerRadius(Math.round(12 * density));
            normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x1AFFFFFF);

            final GradientDrawable focusBg = new GradientDrawable();
            focusBg.setColor(0xFFF8FAFC);
            focusBg.setCornerRadius(Math.round(12 * density));
            focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());

            row.setBackground(normalBg);
            row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    row.setBackground(hasFocus ? focusBg : normalBg);
                    row.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFD0D8E6);
                    row.setTypeface(hasFocus ? UiFonts.MEDIUM : UiFonts.REGULAR);
                }
            });

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    callback.onSelect(index);
                }
            });

            if (firstFocus == null) firstFocus = row;
            listLayout.addView(row);
        }

        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(scroll);

        dialog.setContentView(container);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(360 * density);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.70f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        if (firstFocus != null) firstFocus.requestFocus();
    }

    public static void showInputDialog(
            Context ctx,
            String title,
            String hint,
            final OnTextSubmitted callback) {
        UiPreferences prefs = new UiPreferences(ctx);
        showInputDialog(ctx, title, hint, "", L10n.t(prefs, "search_and_save"), callback);
    }

    public static void showInputDialog(
            Context ctx,
            String title,
            String hint,
            String initialText,
            String buttonLabel,
            final OnTextSubmitted callback) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final UiPreferences uiPrefs = new UiPreferences(ctx);
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int padH = Math.round(22 * density);
        int padV = Math.round(20 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF7161F30, 0xF80B101A});
        panelBg.setCornerRadius(Math.round(22 * density));
        panelBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x34FFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF8FAFC);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(18.5f, 1.15f));
        titleView.setTypeface(UiFonts.MEDIUM);
        container.addView(titleView);

        final EditText input = new EditText(ctx);
        input.setHint(hint);
        if (initialText != null && !initialText.isEmpty()) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }
        input.setHintTextColor(0xFF8E9BB0);
        input.setTextColor(Color.WHITE);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(15f, 1.15f));
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        int pad = Math.round(12 * density);
        input.setPadding(pad, pad, pad, pad);
        final GradientDrawable inputNormalBg = new GradientDrawable();
        inputNormalBg.setColor(0x1EFFFFFF);
        inputNormalBg.setCornerRadius(Math.round(12 * density));
        inputNormalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x34FFFFFF);
        final GradientDrawable inputFocusBg = new GradientDrawable();
        inputFocusBg.setColor(0x2EFFFFFF);
        inputFocusBg.setCornerRadius(Math.round(12 * density));
        inputFocusBg.setStroke(Math.round(2 * density), uiPrefs.getAccentColor());
        input.setBackground(inputFocusBg);
        input.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                input.setBackground(hasFocus ? inputFocusBg : inputNormalBg);
            }
        });
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.topMargin = Math.round(14 * density);
        ip.bottomMargin = Math.round(14 * density);
        input.setLayoutParams(ip);
        container.addView(input);

        final TextView okBtn = new TextView(ctx);
        okBtn.setText(buttonLabel != null ? buttonLabel : L10n.t(uiPrefs, "save"));
        okBtn.setGravity(Gravity.CENTER);
        okBtn.setTextColor(0xFFEAF0FA);
        okBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(14f, 1.15f));
        okBtn.setTypeface(UiFonts.MEDIUM);
        okBtn.setPadding(Math.round(16 * density), Math.round(11 * density),
                Math.round(16 * density), Math.round(11 * density));
        final GradientDrawable okNormalBg = new GradientDrawable();
        okNormalBg.setColor(0x22FFFFFF);
        okNormalBg.setCornerRadius(Math.round(12 * density));
        okNormalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x34FFFFFF);
        final GradientDrawable okFocusBg = new GradientDrawable();
        okFocusBg.setColor(0xFFF8FAFC);
        okFocusBg.setCornerRadius(Math.round(12 * density));
        okFocusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
        okBtn.setBackground(okNormalBg);
        okBtn.setFocusable(true);
        okBtn.setFocusableInTouchMode(false);
        okBtn.setClickable(true);
        okBtn.setDefaultFocusHighlightEnabled(false);
        okBtn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                okBtn.setBackground(hasFocus ? okFocusBg : okNormalBg);
                okBtn.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
            }
        });
        final Runnable submitAction = new Runnable() {
            @Override
            public void run() {
                String q = input.getText() != null ? input.getText().toString().trim() : "";
                dialog.dismiss();
                if (!q.isEmpty()) callback.onSubmit(q);
            }
        };
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    submitAction.run();
                    return true;
                }
                return false;
            }
        });
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submitAction.run();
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
            lp.dimAmount = 0.70f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        input.requestFocus();
    }

    /**
     * D-Pad & remote number-key friendly 4-digit PIN entry modal.
     */
    public static void showPinDialog(
            Context ctx,
            String title,
            String subtitle,
            final OnTextSubmitted callback) {

        final float density = ctx.getResources().getDisplayMetrics().density;
        final UiPreferences uiPrefs = new UiPreferences(ctx);
        final Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final StringBuilder entered = new StringBuilder();

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        int padH = Math.round(22 * density);
        int padV = Math.round(20 * density);
        container.setPadding(padH, padV, padH, padV);

        GradientDrawable panelBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF7161F30, 0xF80B101A});
        panelBg.setCornerRadius(Math.round(22 * density));
        panelBg.setStroke(Math.max(1, Math.round(1.2f * density)), 0x34FFFFFF);
        container.setBackground(panelBg);

        TextView titleView = new TextView(ctx);
        titleView.setText(title);
        titleView.setTextColor(0xFFF8FAFC);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(18f, 1.15f));
        titleView.setTypeface(UiFonts.MEDIUM);
        container.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subView = new TextView(ctx);
            subView.setText(subtitle);
            subView.setTextColor(0xFF9BAAC0);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, uiPrefs.spClamped(12f, 1.15f));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = Math.round(4 * density);
            subView.setLayoutParams(sp);
            container.addView(subView);
        }

        final TextView dotsView = new TextView(ctx);
        dotsView.setText("○   ○   ○   ○");
        dotsView.setTextColor(0xFFFFFFFF);
        dotsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        dotsView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dp.topMargin = Math.round(14 * density);
        dp.bottomMargin = Math.round(14 * density);
        dotsView.setLayoutParams(dp);
        container.addView(dotsView);

        final Runnable updateDots = new Runnable() {
            @Override
            public void run() {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < 4; i++) {
                    if (i > 0) sb.append("   ");
                    sb.append(i < entered.length() ? "●" : "○");
                }
                dotsView.setText(sb.toString());
                if (entered.length() == 4) {
                    String pin = entered.toString();
                    dialog.dismiss();
                    if (callback != null) callback.onSubmit(pin);
                }
            }
        };

        final String delLabel = L10n.t(uiPrefs, "pin_del");
        final String cancelLabel = L10n.t(uiPrefs, "cancel");
        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {delLabel, "0", cancelLabel}
        };

        View firstBtn = null;
        for (int r = 0; r < keys.length; r++) {
            final int rowIdx = r;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = Math.round(6 * density);
            row.setLayoutParams(rp);

            for (int c = 0; c < 3; c++) {
                final int colIdx = c;
                final String key = keys[r][c];
                final TextView btn = new TextView(ctx);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                        0, Math.round(42 * density), 1f);
                bp.setMargins(Math.round(3 * density), 0, Math.round(3 * density), 0);
                btn.setLayoutParams(bp);
                btn.setText(key);
                btn.setSingleLine(true);
                btn.setEllipsize(android.text.TextUtils.TruncateAt.END);
                btn.setGravity(Gravity.CENTER);
                btn.setTextColor(0xFFEAF0FA);
                btn.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                        key.length() == 1 ? 16f : (key.length() > 6 ? 11f : 12.5f));
                btn.setTypeface(UiFonts.MEDIUM);
                btn.setFocusable(true);
                btn.setFocusableInTouchMode(false);
                btn.setClickable(true);
                btn.setDefaultFocusHighlightEnabled(false);

                final GradientDrawable normalBg = new GradientDrawable();
                normalBg.setColor(0x18FFFFFF);
                normalBg.setCornerRadius(Math.round(10 * density));
                normalBg.setStroke(Math.max(1, Math.round(1 * density)), 0x1EFFFFFF);
                final GradientDrawable focusBg = new GradientDrawable();
                focusBg.setColor(0xFFF8FAFC);
                focusBg.setCornerRadius(Math.round(10 * density));
                focusBg.setStroke(Math.max(1, Math.round(1.5f * density)), uiPrefs.getAccentColor());
                btn.setBackground(normalBg);

                btn.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override
                    public void onFocusChange(View v, boolean hasFocus) {
                        btn.setBackground(hasFocus ? focusBg : normalBg);
                        btn.setTextColor(hasFocus ? 0xFF0B0E14 : 0xFFEAF0FA);
                    }
                });
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (rowIdx == 3 && colIdx == 0) {
                            if (entered.length() > 0) {
                                entered.deleteCharAt(entered.length() - 1);
                                updateDots.run();
                            }
                        } else if (rowIdx == 3 && colIdx == 2) {
                            dialog.dismiss();
                        } else if (entered.length() < 4) {
                            entered.append(key);
                            updateDots.run();
                        }
                    }
                });

                if (firstBtn == null) firstBtn = btn;
                row.addView(btn);
            }
            container.addView(row);
        }

        dialog.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(android.content.DialogInterface d, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
                    if (entered.length() < 4) {
                        entered.append((char) ('0' + (keyCode - KeyEvent.KEYCODE_0)));
                        updateDots.run();
                    }
                    return true;
                }
                if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
                    if (entered.length() < 4) {
                        entered.append((char) ('0' + (keyCode - KeyEvent.KEYCODE_NUMPAD_0)));
                        updateDots.run();
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DEL && entered.length() > 0) {
                    entered.deleteCharAt(entered.length() - 1);
                    updateDots.run();
                    return true;
                }
                return false;
            }
        });

        dialog.setContentView(container);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.width = Math.round(310 * density);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = 0.72f;
            win.setAttributes(lp);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }

        dialog.show();
        if (firstBtn != null) firstBtn.requestFocus();
    }
}
