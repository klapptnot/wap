package ari.wap;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class MainActivity extends Activity implements XposedServiceHelper.OnServiceListener {
    private static final String GROUP = "config";
    private static final String UI_PREFS = "ui";
    private static final String WHATSAPP = "com.whatsapp";

    // the default hook signature; class, param class and method are parsed out of it
    private static final String DEF_SMALI = "LX/0qQ;->Bpu(LX/18H;)Z";

    private static final int MSG_OK = 0xFF4CAF50;
    private static final int MSG_ERR = 0xFFF44336;

    // L<class>;-><method>(<params>)<return>
    private static final Pattern SMALI = Pattern.compile(
            "^L([^;\\s]+);->([^\\s(]+)\\(([^)]*)\\)(\\S+)$");

    private final BroadcastReceiver hookLog = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Features.ACTION_FEATURES.equals(intent.getAction())) {
                mergeFeatures(intent.getStringExtra("features"));
                return;
            }
            String msg = intent.getStringExtra("msg");
            if (msg == null) return;
            if (msg.length() > 300) msg = msg.substring(0, 300);
            addLog(msg, intent.getIntExtra("kind", 0));
        }
    };

    // the feature screen reuses this binding
    static volatile XposedService shared;

    private volatile XposedService service;
    private SharedPreferences uiPrefs;
    private LinearLayout root;
    private Palette pal;
    private boolean moduleActive;
    private LinearLayout statusRow;
    private TextView statusTitle;
    private TextView statusSub;
    private ImageView statusIcon;
    private Switch enabled;
    private Switch amoled;
    private Switch dynamicColors;
    private EditText smali;
    private TextView log;
    private int logHint;
    private int logText;
    private View amoledRow;
    private final List<View> rows = new ArrayList<>();
    private final List<TextView> titles = new ArrayList<>();
    private final List<TextView> subs = new ArrayList<>();
    private final List<Switch> switches = new ArrayList<>();
    private final List<ImageView> icons = new ArrayList<>();
    private final List<LogLine> logLines = new ArrayList<>();
    private Button[] buttons;

    private static final int LOG_MAX = 100;

    private static final class LogLine {
        final String text;
        final int kind; // 0 neutral, 1 ok, 2 error

        LogLine(String text, int kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        uiPrefs = getSharedPreferences(UI_PREFS, MODE_PRIVATE);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        // keep content clear of system bars (edge-to-edge on newer targets)
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(pad, pad + bars.top, pad, pad + bars.bottom);
            return insets;
        });

        enabled = new Switch(this);
        enabled.setChecked(true);
        // Save is gone, so the hook switch writes through as soon as it flips
        enabled.setOnCheckedChangeListener((v, checked) -> {
            XposedService s = service;
            if (s != null) {
                s.getRemotePreferences(GROUP).edit().putBoolean("enabled", checked).apply();
            }
        });

        amoled = new Switch(this);
        amoled.setChecked(uiPrefs.getBoolean("amoled", false));
        amoled.setOnCheckedChangeListener((v, checked) -> {
            uiPrefs.edit().putBoolean("amoled", checked).apply();
            applyTheme();
        });

        // Material You colors only exist on Android 12+; below that, stay static
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicColors = new Switch(this);
            dynamicColors.setChecked(uiPrefs.getBoolean("dynamic", true));
            dynamicColors.setOnCheckedChangeListener((v, checked) -> {
                uiPrefs.edit().putBoolean("dynamic", checked).apply();
                applyTheme();
            });
        }

        Button parseApply = new Button(this);
        parseApply.setText("Parse and apply");
        parseApply.setOnClickListener(v -> parseAndApply());

        Button search = new Button(this);
        search.setText("Search");
        search.setOnClickListener(v -> searchAndApply());

        Button appInfo = new Button(this);
        appInfo.setText("WhatsApp app info");
        appInfo.setOnClickListener(v -> openAppInfo());

        Button launch = new Button(this);
        launch.setText("Open WhatsApp");
        launch.setOnClickListener(v -> openWhatsApp());

        buttons = new Button[]{parseApply, search, appInfo, launch};

        // log box: monospaced, read-only, scrolls, long press clears
        log = new TextView(this);
        log.setTextSize(13);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(false);
        log.setMinHeight(dp(96));
        log.setMovementMethod(new ScrollingMovementMethod());
        log.setOnLongClickListener(v -> {
            logLines.clear();
            renderLog(false);
            return true;
        });

        // cards: settings switches plus the entry point to the features screen
        LinearLayout hookRow = switchRow("Hook enabled", "Turn the WhatsApp hook on or off", enabled);
        amoledRow = switchRow("AMOLED dark", "Pure black background in dark mode", amoled);
        LinearLayout dynamicRow = dynamicColors == null ? null
                : switchRow("Material You colors", "Follow your wallpaper palette", dynamicColors);

        // features card: shaped like the switch cards, a chevron where the switch sits
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(chevronDrawable(this, 0xFF666666));
        icons.add(chevron);
        LinearLayout featuresRow = cardRow("Features", "Choose which WhatsApp features are on",
                chevron, () -> startActivity(new Intent(this, FeaturesActivity.class)));

        // status card: red and tappable while the module is off, green and inert once it is on
        statusIcon = new ImageView(this);
        statusRow = cardRow("Module is disabled", "", statusIcon, () -> {
            if (!moduleActive) openLsposed();
        });
        statusTitle = titles.get(titles.size() - 1);
        statusSub = subs.get(subs.size() - 1);

        // status and cards, then the one field, the buttons, the features card and the log
        root.addView(statusRow);
        root.addView(hookRow);
        root.addView(amoledRow);
        if (dynamicRow != null) root.addView(dynamicRow);
        smali = field(root, "SMALI", DEF_SMALI);
        root.addView(buttonRow(parseApply, search));
        root.addView(buttonRow(appInfo, launch));
        root.addView(featuresRow);
        root.addView(log, logParams());
        setContentView(root);

        applyTheme();

        // exported, the sender is the WhatsApp process
        IntentFilter filter = new IntentFilter(Features.ACTION_LOG);
        filter.addAction(Features.ACTION_FEATURES);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(hookLog, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(hookLog, filter);
        }

        XposedServiceHelper.registerListener(this);
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(hookLog);
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyTheme();
    }

    private void applyTheme() {
        boolean dynamic = dynamicColors != null && dynamicColors.isChecked();
        pal = Palette.resolve(this, dynamic, amoled.isChecked());
        boolean dark = pal.dark;
        int bg = pal.bg, text = pal.text, hint = pal.hint, accent = pal.accent;

        root.setBackgroundColor(bg);

        // AMOLED only makes sense on a dark background
        amoled.setEnabled(dark);
        amoledRow.setAlpha(dark ? 1f : 0.5f);

        // switch rows: soft tonal fill, accent when on
        int onAccent = contrast(accent);
        int rowFill = (text & 0x00FFFFFF) | 0x14000000;
        int rowRipple = (text & 0x00FFFFFF) | 0x22000000;
        for (View r : rows) {
            r.setBackground(new RippleDrawable(ColorStateList.valueOf(rowRipple),
                    fill(rowFill), fill(0xFFFFFFFF)));
            r.setPadding(dp(16), dp(8), dp(12), dp(8));
        }
        for (TextView t : titles) t.setTextColor(text);
        for (TextView d : subs) d.setTextColor(hint);
        int[][] states = {{android.R.attr.state_checked}, {}};
        ColorStateList thumb = new ColorStateList(states, new int[]{onAccent, hint});
        ColorStateList track = new ColorStateList(states,
                new int[]{accent, (hint & 0x00FFFFFF) | 0x66000000});
        for (Switch sw : switches) {
            sw.setThumbTintList(thumb);
            sw.setTrackTintList(track);
        }

        // the one input left: monospaced, outlined in the accent
        smali.setTextColor(text);
        smali.setHintTextColor(hint);
        smali.setTypeface(Typeface.MONOSPACE);
        smali.setBackground(outline(accent));
        smali.setPadding(dp(12), dp(10), dp(12), dp(10));

        // the features chevron follows the theme too
        for (ImageView iv : icons) iv.setImageDrawable(chevronDrawable(this, hint));

        // buttons: accent fill, text picked for contrast
        int ripple = (onAccent & 0x00FFFFFF) | 0x33000000;
        for (Button b : buttons) {
            b.setTextColor(onAccent);
            b.setStateListAnimator(null);
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple),
                    fill(accent), fill(0xFFFFFFFF)));
        }

        // log box: neutral outline
        log.setBackground(outline(hint));
        log.setPadding(dp(12), dp(10), dp(12), dp(10));
        logHint = hint;
        logText = text;
        renderLog(false);

        // last, so the card keeps its own colors over the tonal rows
        updateStatus();
    }

    // red + tappable when the module is off, green + inert when it is on
    private void updateStatus() {
        if (pal == null) return;
        boolean dynamic = dynamicColors != null && dynamicColors.isChecked();
        int color;
        if (moduleActive) {
            // Monet accent with Material You, plain green otherwise
            color = dynamic ? pal.accent : MSG_OK;
        } else {
            // Material error tones with Material You, plain red otherwise
            color = dynamic ? (pal.dark ? 0xFFFFB4AB : 0xFFBA1A1A) : MSG_ERR;
        }

        statusTitle.setText(moduleActive ? "Module is active" : "Module is disabled");
        statusSub.setText(moduleActive ? "Connected to LSPosed"
                : "Tap to open LSPosed and enable it");
        statusIcon.setImageDrawable(moduleActive ? checkDrawable(color)
                : chevronDrawable(this, color));

        GradientDrawable card = fill((color & 0x00FFFFFF) | 0x26000000);
        card.setStroke(dp(1), color);
        if (moduleActive) {
            statusRow.setBackground(card);
        } else {
            statusRow.setBackground(new RippleDrawable(
                    ColorStateList.valueOf((color & 0x00FFFFFF) | 0x33000000),
                    card, fill(0xFFFFFFFF)));
        }
        // nothing to do while it is active, so no tap and no ripple
        statusRow.setClickable(!moduleActive);
    }

    // the dialer secret code LSPosed answers to; the broadcast is protected, so it needs root
    private void openLsposed() {
        addLog("Opening LSPosed, needs root", 0);
        new Thread(() -> {
            String action = Build.VERSION.SDK_INT >= 29
                    ? "android.telephony.action.SECRET_CODE"
                    : "android.provider.Telephony.SECRET_CODE";
            String cmd = "am broadcast -a " + action
                    + " -d android_secret_code://5776733 android";
            try {
                Process proc = new ProcessBuilder("su", "-c", cmd)
                        .redirectErrorStream(true).start();
                if (!proc.waitFor(15, TimeUnit.SECONDS)) {
                    proc.destroy();
                    runOnUiThread(() -> addLog("Not working: su timed out", 2));
                    return;
                }
                int code = proc.exitValue();
                runOnUiThread(() -> addLog(code == 0 ? "LSPosed broadcast sent"
                        : "Not working: su exited with " + code, code == 0 ? 1 : 2));
            } catch (Exception e) {
                runOnUiThread(() -> addLog(
                        "Not working: no root, open LSPosed from the dialer code", 2));
            }
        }).start();
    }

    // title + subtitle card with one trailing view: a switch, or a chevron
    private LinearLayout cardRow(String title, String sub, View end, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setClickable(true);
        row.setOnClickListener(v -> onClick.run());

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(16);
        TextView d = new TextView(this);
        d.setText(sub);
        d.setTextSize(12);
        labels.addView(t);
        labels.addView(d);

        row.addView(labels, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(end, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        row.setLayoutParams(lp);

        rows.add(row);
        titles.add(t);
        subs.add(d);
        return row;
    }

    private LinearLayout switchRow(String title, String sub, Switch sw) {
        LinearLayout row = cardRow(title, sub, sw, () -> {
            if (sw.isEnabled()) sw.toggle();
        });
        switches.add(sw);
        return row;
    }

    private void renderLog(boolean toEnd) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (logLines.isEmpty()) {
            sb.append("log empty");
            sb.setSpan(new ForegroundColorSpan(logHint), 0, sb.length(), 0);
        } else {
            for (int i = 0; i < logLines.size(); i++) {
                LogLine l = logLines.get(i);
                int start = sb.length();
                sb.append(l.text);
                sb.setSpan(new ForegroundColorSpan(
                        l.kind == 1 ? MSG_OK : l.kind == 2 ? MSG_ERR : logText),
                        start, sb.length(), 0);
                if (i < logLines.size() - 1) sb.append('\n');
            }
        }
        log.setText(sb);
        if (toEnd) log.post(this::scrollLogToEnd);
    }

    private void scrollLogToEnd() {
        Layout l = log.getLayout();
        if (l == null) return;
        int visible = log.getHeight() - log.getTotalPaddingTop() - log.getTotalPaddingBottom();
        log.scrollTo(0, Math.max(0, l.getLineTop(l.getLineCount()) - visible));
    }

    // trailing chevron drawn from a 24dp path, tinted with the given color
    Drawable chevronDrawable(Context ctx, int color) {
        Path path = new Path();
        path.moveTo(10f, 6f);
        path.lineTo(8.59f, 7.41f);
        path.lineTo(13.17f, 12f);
        path.lineTo(8.59f, 16.59f);
        path.lineTo(10f, 18f);
        path.lineTo(16f, 12f);
        path.close();
        return pathDrawable(path, color);
    }

    // trailing check mark, same 24dp grid
    private Drawable checkDrawable(int color) {
        Path path = new Path();
        path.moveTo(9f, 16.17f);
        path.lineTo(4.83f, 12f);
        path.lineTo(3.41f, 13.41f);
        path.lineTo(9f, 19f);
        path.lineTo(21f, 7f);
        path.lineTo(19.59f, 5.59f);
        path.close();
        return pathDrawable(path, color);
    }

    // a 24-unit path scaled into whatever bounds the ImageView gives it
    private Drawable pathDrawable(Path path, int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        final int size = dp(24);
        return new Drawable() {
            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                float scale = Math.min(b.width(), b.height()) / 24f;
                c.save();
                c.translate(b.left, b.top);
                c.scale(scale, scale);
                c.drawPath(path, paint);
                c.restore();
            }

            // the path has no size of its own, so give the ImageView one
            @Override
            public int getIntrinsicWidth() {
                return size;
            }

            @Override
            public int getIntrinsicHeight() {
                return size;
            }

            @Override
            public void setAlpha(int a) {
                paint.setAlpha(a);
            }

            @Override
            public void setColorFilter(ColorFilter cf) {
                paint.setColorFilter(cf);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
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

    // near-black or white, whichever reads better on the given color
    private static int contrast(int c) {
        double l = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
        return l > 0.6 ? 0xFF1A1A1A : 0xFFFFFFFF;
    }

    private LinearLayout buttonRow(Button a, Button b) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(a, cell());
        if (b != null) row.addView(b, cell());
        return row;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        return lp;
    }

    private LinearLayout.LayoutParams logParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.setMargins(dp(4), dp(8), dp(4), dp(4));
        return lp;
    }

    private LinearLayout.LayoutParams boxParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), dp(8), dp(4), dp(4));
        return lp;
    }

    // new members join the discovered list, and the enabled list too if "enable by default" is on
    private void mergeFeatures(String incoming) {
        XposedService s = service;
        if (incoming == null || s == null) {
            addLog("Not working: features reported but module inactive, not saved", 2);
            return;
        }
        SharedPreferences p = s.getRemotePreferences(GROUP);
        Map<String, Features.Entry> known =
                Features.parseDiscovered(p.getString(Features.KEY_DISCOVERED, ""));
        Set<String> on = Features.parseNames(
                p.getString(Features.KEY_ENABLED, Features.DEF_ENABLED));
        boolean byDefault = p.getBoolean(Features.KEY_DEFAULT, false);

        int added = 0;
        for (Features.Entry e : Features.parseDiscovered(incoming).values()) {
            if (!known.containsKey(e.name)) {
                added++;
                if (byDefault) on.add(e.name);
            }
            known.put(e.name, e);
        }

        String disc = Features.encodeDiscovered(known.values());
        String en = Features.encodeNames(on);
        p.edit()
                .putString(Features.KEY_DISCOVERED, disc)
                .putString(Features.KEY_ENABLED, en)
                .apply();
        addLog("features: " + known.size() + " discovered, " + added + " new", 1);
    }

    private void setMessage(String text, boolean ok) {
        addLog(text, ok ? 1 : 2);
    }

    private void addLog(String text, int kind) {
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        logLines.add(new LogLine(stamp + " " + text, kind));
        while (logLines.size() > LOG_MAX) logLines.remove(0);
        renderLog(true);
    }

    private void searchAndApply() {
        setMessage("Searching WhatsApp...", true);
        new Thread(() -> {
            try {
                ApplicationInfo ai = getPackageManager().getApplicationInfo(WHATSAPP, 0);
                List<String> paths = new ArrayList<>();
                if (ai.sourceDir != null) paths.add(ai.sourceDir);
                if (ai.splitSourceDirs != null) Collections.addAll(paths, ai.splitSourceDirs);

                Dex.Result result = Dex.find(paths);
                runOnUiThread(() -> {
                    if (result.ref == null) {
                        StringBuilder sb = new StringBuilder("Not working: ").append(result.error);
                        if (!result.candidates.isEmpty()) {
                            sb.append(" | candidates:");
                            for (Dex.Ref r : result.candidates) sb.append(' ').append(r.smali());
                        }
                        sb.append(" | apks: ").append(result.paths);
                        setMessage(sb.toString(), false);
                        return;
                    }
                    smali.setText(result.ref.smali());
                    parseAndApply();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> setMessage(
                        "Not working: " + t.getClass().getSimpleName() + ": " + t.getMessage(), false));
            }
        }, "wap-search").start();
    }

    private void parseAndApply() {
        String raw = smali.getText().toString().trim();
        Matcher m = SMALI.matcher(raw);
        if (!m.matches()) {
            setMessage("Not working: couldn't parse smali", false);
            return;
        }

        String clsName = m.group(1).replace('/', '.');
        String methodName = m.group(2);
        List<String> params = splitParams(m.group(3));

        // the hook matches exactly one object parameter
        String pclsName = null;
        if (params.size() == 1) {
            String p = params.get(0);
            if (p.length() > 2 && p.startsWith("L") && p.endsWith(";")) {
                pclsName = p.substring(1, p.length() - 1).replace('/', '.');
            }
        }
        if (pclsName == null) {
            setMessage("Not working: needs exactly one object parameter", false);
            return;
        }

        XposedService s = service;
        if (s == null) {
            setMessage("Not working: module inactive so not saved", false);
            return;
        }

        s.getRemotePreferences(GROUP).edit()
                .putString("class", clsName)
                .putString("pclass", pclsName)
                .putString("method", methodName)
                .putString("smali", raw)
                .apply();

        setMessage("Matches: force-stop WhatsApp to try", true);
    }

    private static List<String> splitParams(String params) {
        List<String> types = new ArrayList<>();
        int i = 0;
        while (i < params.length()) {
            int start = i;
            while (i < params.length() && params.charAt(i) == '[') i++;
            if (i >= params.length()) break;
            char c = params.charAt(i);
            if (c == 'L') {
                int end = params.indexOf(';', i);
                if (end < 0) break;
                types.add(params.substring(start, end + 1));
                i = end + 1;
            } else {
                types.add(params.substring(start, i + 1));
                i++;
            }
        }
        return types;
    }

    private EditText field(LinearLayout parent, String hint, String def) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(def);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        parent.addView(e, boxParams());
        return e;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void openAppInfo() {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + WHATSAPP));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Couldn't open app info", Toast.LENGTH_SHORT).show();
        }
    }

    private void openWhatsApp() {
        Intent i = getPackageManager().getLaunchIntentForPackage(WHATSAPP);
        if (i == null) {
            Toast.makeText(this, "WhatsApp not installed", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "WhatsApp not installed", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onServiceBind(XposedService s) {
        service = s;
        shared = s;
        SharedPreferences p = s.getRemotePreferences(GROUP);
        runOnUiThread(() -> {
            moduleActive = true;
            updateStatus();
            enabled.setChecked(p.getBoolean("enabled", true));
            smali.setText(p.getString("smali", DEF_SMALI));
            setMessage("Working: module active, config loaded", true);
        });
    }

    @Override
    public void onServiceDied(XposedService s) {
        service = null;
        shared = null;
        runOnUiThread(() -> {
            moduleActive = false;
            updateStatus();
            setMessage("Not working: module inactive", false);
        });
    }
}
