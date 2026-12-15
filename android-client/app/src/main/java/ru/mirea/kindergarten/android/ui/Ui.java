package ru.mirea.kindergarten.android.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

final class Ui {
    private static final int TEXT_COLOR = 0xff253544;
    private static final int MUTED_COLOR = 0xff63717e;
    private static final int PRIMARY_COLOR = 0xff315f8c;

    private Ui() {}

    static LinearLayout vertical(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    static LinearLayout horizontal(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(android.view.Gravity.CENTER_VERTICAL);
        layout.setBaselineAligned(false);
        return layout;
    }

    static TextView text(Context context, String value, float size) {
        TextView view = new TextView(context);
        view.setText(value == null ? "" : value);
        view.setTextSize(size);
        view.setTextColor(size < 15 ? MUTED_COLOR : TEXT_COLOR);
        view.setLineSpacing(dp(context, 2), 1f);
        return view;
    }

    static TextView heading(Context context, String value) {
        TextView view = text(context, value, 20);
        view.setTextColor(TEXT_COLOR);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    static EditText input(Context context, String hint) {
        return input(context, hint, InputType.TYPE_CLASS_TEXT);
    }

    static EditText input(Context context, String hint, int inputType) {
        EditText view = new EditText(context);
        view.setSingleLine(true);
        view.setHint(hint);
        view.setInputType(inputType);
        view.setTextSize(16);
        view.setTextColor(TEXT_COLOR);
        view.setHintTextColor(MUTED_COLOR);
        view.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xfff8fafc);
        background.setCornerRadius(dp(context, 14));
        background.setStroke(dp(context, 1), 0xffdce4ec);
        view.setBackground(background);
        return view;
    }

    static AppCompatButton button(Context context, String label, Runnable action) {
        MaterialButton button = new MaterialButton(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setCornerRadius(dp(context, 14));
        button.setRippleColor(android.content.res.ColorStateList.valueOf(0x33315f8c));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setMinHeight(dp(context, 48));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    static TextView pill(Context context, String label, boolean highlighted) {
        TextView view = text(context, label, 12);
        view.setTextColor(highlighted ? Color.WHITE : PRIMARY_COLOR);
        view.setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5));
        GradientDrawable background = new GradientDrawable();
        background.setColor(highlighted ? PRIMARY_COLOR : 0xffe7eff7);
        background.setCornerRadius(dp(context, 20));
        view.setBackground(background);
        return view;
    }

    static MaterialCardView card(Context context) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(Color.WHITE);
        card.setRadius(dp(context, 20));
        card.setStrokeWidth(dp(context, 1));
        card.setStrokeColor(0xffe1e8ef);
        card.setCardElevation(dp(context, 1));
        card.setUseCompatPadding(true);
        return card;
    }

    static Spinner spinner(Context context, String[] values) {
        Spinner spinner = new Spinner(context);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                context, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    static void add(LinearLayout parent, View child, Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, 4);
        params.bottomMargin = dp(context, 4);
        parent.addView(child, params);
    }

    static void addWrap(LinearLayout parent, View child, Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.rightMargin = dp(context, 8);
        parent.addView(child, params);
    }

    static void addWeighted(LinearLayout parent, View child, Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        params.leftMargin = dp(context, 4);
        params.rightMargin = dp(context, 4);
        parent.addView(child, params);
    }

    static void gap(LinearLayout parent, Context context, int heightDp) {
        View gap = new View(context);
        parent.addView(gap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
