package ari.wap;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class MainActivity extends Activity implements XposedServiceHelper.OnServiceListener {
    private static final String GROUP = "config";
    private static final String UI_PREFS = "ui";
    private static final String WHATSAPP = "com.whatsapp";

    private static final int BG_LIGHT = 0xFFFFFFFF;
    private static final int BG_DARK = 0xFF16161B;
    private static final int BG_AMOLED = 0xFF000000;

    private static final int TEXT_LIGHT = 0xFF1A1A1A;
    private static final int TEXT_DARK = 0xFFEDEDED;
    private static final int HINT_LIGHT = 0xFF6B6B6B;
    private static final int HINT_DARK = 0xFF9A9AA0;

    private static final int MSG_OK = 0xFF4CAF50;
    private static final int MSG_ERR = 0xFFF44336;

    // L<class>;-><method>(<params>)<return>
    private static final Pattern SMALI = Pattern.compile(
            "^L([^;\\s]+);->([^\\s(]+)\\(([^)]*)\\)(\\S+)$");

    private volatile XposedService service;
    private SharedPreferences uiPrefs;
    private LinearLayout root;
    private TextView status;
    private Switch enabled;
    private Switch amoled;
    private Switch dynamicColors;
    private EditText cls, pcls, method, smali;
    private TextView message;
    private int messageState; // 0 = neutral, 1 = ok, 2 = error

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

        status = new TextView(this);
        status.setTextSize(18);
        status.setText("Module: not active");

        enabled = new Switch(this);
        enabled.setText("Hook enabled");
        enabled.setChecked(true);

        amoled = new Switch(this);
        amoled.setText("AMOLED dark");
        amoled.setChecked(uiPrefs.getBoolean("amoled", false));
        amoled.setOnCheckedChangeListener((v, checked) -> {
            uiPrefs.edit().putBoolean("amoled", checked).apply();
            applyTheme();
        });

        // Material You colors only exist on Android 12+; below that, stay static
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicColors = new Switch(this);
            dynamicColors.setText("Material You colors");
            dynamicColors.setChecked(uiPrefs.getBoolean("dynamic", true));
            dynamicColors.setOnCheckedChangeListener((v, checked) -> {
                uiPrefs.edit().putBoolean("dynamic", checked).apply();
                applyTheme();
            });
        }

        cls = field(root, "CLASS", "X.0pp");
        pcls = field(root, "PARAM_CLASS", "X.1Ao");
        method = field(root, "METHOD", "Be2");
        smali = field(root, "SMALI", "LX/0pp;->Be2(LX/1A0;)Z");

        Button parseApply = new Button(this);
        parseApply.setText("Parse and apply");
        parseApply.setOnClickListener(v -> parseAndApply());

        message = new TextView(this);
        message.setTextSize(14);
        message.setText("Not working: nothing applied yet");
        messageState = 2;

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> save());

        Button appInfo = new Button(this);
        appInfo.setText("WhatsApp app info");
        appInfo.setOnClickListener(v -> openAppInfo());

        Button launch = new Button(this);
        launch.setText("Open WhatsApp");
        launch.setOnClickListener(v -> openWhatsApp());

        // status + switches go above the fields
        root.addView(status, 0);
        root.addView(enabled, 1);
        root.addView(amoled, 2);
        if (dynamicColors != null) root.addView(dynamicColors, 3);
        root.addView(parseApply);
        root.addView(message);
        root.addView(save);
        root.addView(appInfo);
        root.addView(launch);
        setContentView(root);

        applyTheme();

        XposedServiceHelper.registerListener(this);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyTheme();
    }

    private boolean isDarkMode() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyTheme() {
        boolean dark = isDarkMode();
        boolean dynamic = dynamicColors != null && dynamicColors.isChecked();

        int bg, text, hint, accent, ok, err;
        if (dynamic) {
            // wallpaper-derived Material You palette (overridden by SystemUI's overlay)
            bg = sysColor(dark ? android.R.color.system_background_dark
                    : android.R.color.system_background_light, dark ? BG_DARK : BG_LIGHT);
            text = sysColor(dark ? android.R.color.system_on_surface_dark
                    : android.R.color.system_on_surface_light, dark ? TEXT_DARK : TEXT_LIGHT);
            hint = sysColor(dark ? android.R.color.system_on_surface_variant_dark
                    : android.R.color.system_on_surface_variant_light,
                    dark ? HINT_DARK : HINT_LIGHT);
            accent = sysColor(dark ? android.R.color.system_primary_dark
                    : android.R.color.system_primary_light, text);
            ok = accent;
            err = sysColor(dark ? android.R.color.system_error_dark
                    : android.R.color.system_error_light, MSG_ERR);
        } else {
            bg = dark ? BG_DARK : BG_LIGHT;
            text = dark ? TEXT_DARK : TEXT_LIGHT;
            hint = dark ? HINT_DARK : HINT_LIGHT;
            accent = text;
            ok = MSG_OK;
            err = MSG_ERR;
        }
        if (dark && amoled.isChecked()) bg = BG_AMOLED;

        root.setBackgroundColor(bg);

        status.setTextColor(text);
        enabled.setTextColor(text);
        amoled.setTextColor(text);
        if (dynamicColors != null) dynamicColors.setTextColor(text);
        // AMOLED only makes sense on a dark background
        amoled.setEnabled(dark);

        for (EditText e : new EditText[]{cls, pcls, method, smali}) {
            e.setTextColor(text);
            e.setHintTextColor(hint);
            e.setBackgroundTintList(ColorStateList.valueOf(accent));
        }

        message.setTextColor(messageState == 1 ? ok : messageState == 2 ? err : text);
    }

    private int sysColor(int resId, int fallback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fallback;
        try {
            return getResources().getColor(resId, getTheme());
        } catch (Resources.NotFoundException e) {
            return fallback;
        }
    }

    private void setMessage(String text, boolean ok) {
        messageState = ok ? 1 : 2;
        message.setText(text);
        applyTheme();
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
            setMessage("Not working: module inactive", false);
            return;
        }

        s.getRemotePreferences(GROUP).edit()
                .putString("class", clsName)
                .putString("pclass", pclsName)
                .putString("method", methodName)
                .putString("smali", raw)
                .apply();

        cls.setText(clsName);
        pcls.setText(pclsName);
        method.setText(methodName);

        setMessage("Working: applied from smali", true);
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
        parent.addView(e);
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

    private void save() {
        XposedService s = service;
        if (s == null) {
            Toast.makeText(this, "Module not active, can't save", Toast.LENGTH_SHORT).show();
            return;
        }
        s.getRemotePreferences(GROUP).edit()
                .putBoolean("enabled", enabled.isChecked())
                .putString("class", cls.getText().toString().trim())
                .putString("pclass", pcls.getText().toString().trim())
                .putString("method", method.getText().toString().trim())
                .putString("smali", smali.getText().toString().trim())
                .apply();
        Toast.makeText(this, "Saved, force-stop the target app", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onServiceBind(XposedService s) {
        service = s;
        SharedPreferences p = s.getRemotePreferences(GROUP);
        runOnUiThread(() -> {
            status.setText("Module: active");
            enabled.setChecked(p.getBoolean("enabled", true));
            cls.setText(p.getString("class", "X.0pp"));
            pcls.setText(p.getString("pclass", "X.1Ao"));
            method.setText(p.getString("method", "Be2"));
            smali.setText(p.getString("smali", "LX/0pp;->Be2(LX/1A0;)Z"));
        });
    }

    @Override
    public void onServiceDied(XposedService s) {
        service = null;
        runOnUiThread(() -> status.setText("Module: not active"));
    }
}
