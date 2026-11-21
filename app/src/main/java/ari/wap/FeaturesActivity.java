package ari.wap;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class FeaturesActivity extends Activity implements XposedServiceHelper.OnServiceListener {
    private static final String GROUP = "config";

    private volatile XposedService service;
    private Palette pal;
    private LinearLayout list;
    private Switch byDefault;
    private final Set<String> enabled = new LinkedHashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences ui = getSharedPreferences("ui", MODE_PRIVATE);
        pal = Palette.resolve(this, ui.getBoolean("dynamic", true), ui.getBoolean("amoled", false));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(pad, pad + bars.top, pad, pad + bars.bottom);
            return insets;
        });

        TextView title = label("Features", 18, pal.text);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.setMargins(dp(4), 0, dp(4), dp(8));
        root.addView(title, tp);

        root.addView(defaultRow());

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView note = label("Changes apply after force-stopping WhatsApp", 12, pal.hint);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        np.setMargins(dp(4), dp(12), dp(4), 0);
        root.addView(note, np);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(pal.bg);
        scroll.addView(root);
        setContentView(scroll);

        XposedService s = MainActivity.shared;
        if (s != null) {
            load(s);
        } else {
            XposedServiceHelper.registerListener(this);
        }
    }

    // outlined in the accent with an italic description, so it reads apart from the entries
    private LinearLayout defaultRow() {
        byDefault = new Switch(this);
        ColorStateList thumb = new ColorStateList(checkedStates(),
                new int[]{Palette.contrast(pal.mark), pal.hint});
        ColorStateList track = new ColorStateList(checkedStates(),
                new int[]{pal.mark, alpha(pal.hint, 0x66)});
        byDefault.setThumbTintList(thumb);
        byDefault.setTrackTintList(track);

        LinearLayout row = baseRow();
        row.setBackground(outline(pal.mark));
        row.setOnClickListener(v -> byDefault.toggle());

        TextView t = label("Enable by default", 16, pal.text);
        TextView d = label("New features start enabled", 12, pal.hint);
        d.setTypeface(null, Typeface.ITALIC);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(t);
        labels.addView(d);

        row.addView(labels, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(byDefault);
        return row;
    }

    private LinearLayout featureRow(Features.Entry e) {
        LinearLayout row = baseRow();
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(pal.text, 0x22)),
                fill(alpha(pal.text, 0x14)), fill(0xFFFFFFFF)));

        TextView name = label(e.name, 15, pal.text);
        name.setTypeface(Typeface.MONOSPACE);
        String idx = e.index >= 0 ? String.valueOf(e.index) : "?";
        TextView sub = label(idx + ", persists launch: " + e.persists, 12, pal.hint);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(name);
        labels.addView(sub);

        CheckBox cb = new CheckBox(this);
        cb.setButtonTintList(new ColorStateList(checkedStates(), new int[]{pal.mark, pal.hint}));
        cb.setChecked(enabled.contains(e.name));
        cb.setOnCheckedChangeListener((v, on) -> {
            if (on) enabled.add(e.name);
            else enabled.remove(e.name);
            saveEnabled();
        });
        row.setOnClickListener(v -> cb.toggle());

        row.addView(labels, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(cb);
        return row;
    }

    private void saveEnabled() {
        XposedService s = service;
        if (s == null) return;
        s.getRemotePreferences(GROUP).edit()
                .putString(Features.KEY_ENABLED, Features.encodeNames(enabled))
                .apply();
    }

    private void load(XposedService s) {
        service = s;
        SharedPreferences p = s.getRemotePreferences(GROUP);
        String disc = p.getString(Features.KEY_DISCOVERED, "");
        String on = p.getString(Features.KEY_ENABLED, Features.DEF_ENABLED);
        boolean def = p.getBoolean(Features.KEY_DEFAULT, false);

        runOnUiThread(() -> {
            enabled.clear();
            enabled.addAll(Features.parseNames(on));

            byDefault.setOnCheckedChangeListener(null);
            byDefault.setChecked(def);
            byDefault.setOnCheckedChangeListener((v, checked) -> {
                XposedService x = service;
                if (x == null) return;
                x.getRemotePreferences(GROUP).edit()
                        .putBoolean(Features.KEY_DEFAULT, checked)
                        .apply();
            });

            list.removeAllViews();
            List<Features.Entry> entries = new ArrayList<>(Features.parseDiscovered(disc).values());
            Collections.sort(entries, (a, b) -> Integer.compare(a.index, b.index));
            if (entries.isEmpty()) {
                list.addView(label("No features discovered yet. They are reported on the hook's "
                        + "first call after WhatsApp starts.", 14, pal.hint));
            }
            for (Features.Entry e : entries) list.addView(featureRow(e));
        });
    }

    @Override
    public void onServiceBind(XposedService s) {
        load(s);
    }

    @Override
    public void onServiceDied(XposedService s) {
        service = null;
    }

    private LinearLayout baseRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setClickable(true);
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.setLayoutParams(lp);
        return row;
    }

    private TextView label(String text, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private static int[][] checkedStates() {
        return new int[][]{{android.R.attr.state_checked}, {}};
    }

    private static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private GradientDrawable outline(int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(8));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable fill(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(8));
        d.setColor(color);
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
