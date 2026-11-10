package ari.wap;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class MainActivity extends Activity implements XposedServiceHelper.OnServiceListener {
    private static final String GROUP = "config";

    private volatile XposedService service;
    private TextView status;
    private Switch enabled;
    private EditText cls, pcls, method;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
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

        cls = field(root, "CLASS", "X.0pp");
        pcls = field(root, "PARAM_CLASS", "X.1Ao");
        method = field(root, "METHOD", "Be2");

        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> save());

        // status + switch go above the fields
        root.addView(status, 0);
        root.addView(enabled, 1);
        root.addView(save);
        setContentView(root);

        XposedServiceHelper.registerListener(this);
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
        });
    }

    @Override
    public void onServiceDied(XposedService s) {
        service = null;
        runOnUiThread(() -> status.setText("Module: not active"));
    }
}
