package ari.wap;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.Toast;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SettingsActivity
  extends Screen implements XposedServiceHelper.OnServiceListener {
  private static final String WHATSAPP = "com.whatsapp";

  // the default hook signature; class, param class and method are parsed out of
  // it
  private static final String DEF_SMALI = "LX/0qQ;->Bpu(LX/18H;)Z";

  // L<class>;-><method>(<params>)<return>
  private static final Pattern SMALI =
    Pattern.compile ("^L([^;\\s]+);->([^\\s(]+)\\(([^)]*)\\)(\\S+)$");

  private volatile XposedService service;
  private boolean loading;

  private Switch enabled;
  private Switch amoled;
  private Switch dynamicColors;
  private Switch allowShell;
  private EditText smali;
  private View amoledRow;
  private Button appInfoButton;
  private volatile boolean rootAvailable;

  private Slider logMax;
  private Slider logChars;
  private Slider bridgeTtl;
  private Slider bridgeRate;
  private Slider contactLimit;
  private Slider readLimit;
  private Slider cacheMinutes;
  private Slider queryTimeout;
  private Slider readyTtl;
  private Slider warmup;

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);
    addHeader ("Settings", true, null, null);

    enabled = new Switch (this);
    enabled.setChecked (true);
    enabled.setOnCheckedChangeListener ((v, checked) -> {
      if (loading)
        return;
      writeBool ("enabled", checked);
    });

    amoled = new Switch (this);
    amoled.setChecked (uiPrefs.getBoolean ("amoled", false));
    amoled.setOnCheckedChangeListener ((v, checked) -> {
      uiPrefs.edit ().putBoolean ("amoled", checked).apply ();
      applyTheme ();
    });

    // Material You colors only exist on Android 12+; below that, stay static
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      dynamicColors = new Switch (this);
      dynamicColors.setChecked (uiPrefs.getBoolean ("dynamic", true));
      dynamicColors.setOnCheckedChangeListener ((v, checked) -> {
        uiPrefs.edit ().putBoolean ("dynamic", checked).apply ();
        applyTheme ();
      });
    }

    allowShell = new Switch (this);
    allowShell.setOnCheckedChangeListener ((v, checked) -> {
      if (loading)
        return;
      writeBool (Settings.KEY_ALLOW_SHELL, checked);
    });

    Button parseApply = button ("Parse and apply", this::parseAndApply);
    Button search = button ("Search", this::searchAndApply);
    appInfoButton = button ("WhatsApp app info", this::onAppInfoClick);
    Button launch = button ("Open WhatsApp", this::openWhatsApp);

    section ("Hook");
    switchRow ("Hook enabled", "Turn the WhatsApp hook on or off", enabled);
    smali = fieldCard ("SMALI signature", DEF_SMALI, DEF_SMALI);
    buttonRow (parseApply, search);

    section ("Appearance");
    amoledRow =
      switchRow ("AMOLED dark", "Pure black background in dark mode", amoled);
    if (dynamicColors != null) {
      switchRow (
        "Material You colors", "Follow your wallpaper palette", dynamicColors
      );
    }

    section ("Log");
    logMax = sliderCard (
      "Max log lines",
      "Older lines are dropped",
      10,
      500,
      Settings.DEF_LOG_MAX,
      "",
      v -> writeInt (Settings.KEY_LOG_MAX, v)
    );
    logChars = sliderCard (
      "Max line length",
      "Longer lines are truncated",
      100,
      1000,
      Settings.DEF_LOG_CHARS,
      " chars",
      v -> writeInt (Settings.KEY_LOG_CHARS, v)
    );

    section ("Bridge");
    bridgeTtl = sliderCard (
      "Token TTL",
      "How long contact tokens stay valid",
      1,
      1440,
      Bridge.DEF_TTL,
      " min",
      v -> writeInt (Bridge.KEY_TTL, v)
    );
    bridgeRate = sliderCard (
      "Send rate limit",
      "Minimum gap between sends",
      0,
      60,
      Settings.DEF_BRIDGE_RATE,
      " s",
      v -> writeInt (Settings.KEY_BRIDGE_RATE, v)
    );
    contactLimit = sliderCard (
      "Contact query limit",
      "Maximum contacts returned",
      10,
      200,
      Settings.DEF_CONTACT_LIMIT,
      "",
      v -> writeInt (Settings.KEY_CONTACT_LIMIT, v)
    );
    readLimit = sliderCard (
      "Read message limit",
      "Default messages returned",
      5,
      100,
      Settings.DEF_READ_LIMIT,
      "",
      v -> writeInt (Settings.KEY_READ_LIMIT, v)
    );
    cacheMinutes = sliderCard (
      "Contact cache",
      "How long contacts are cached",
      0,
      60,
      Settings.DEF_CACHE_MINUTES,
      " min",
      v -> writeInt (Settings.KEY_CACHE_MINUTES, v)
    );
    queryTimeout = sliderCard (
      "Query timeout",
      "How long to wait for the hook",
      1,
      30,
      Settings.DEF_QUERY_TIMEOUT,
      " s",
      v -> writeInt (Settings.KEY_QUERY_TIMEOUT, v)
    );
    readyTtl = sliderCard (
      "Ready TTL",
      "How long a ready hook is trusted",
      5,
      120,
      Settings.DEF_READY_TTL,
      " s",
      v -> writeInt (Settings.KEY_READY_TTL, v)
    );
    warmup = sliderCard (
      "Warm-up wait",
      "How long to wait for WhatsApp to start",
      1,
      15,
      Settings.DEF_WARMUP,
      " s",
      v -> writeInt (Settings.KEY_WARMUP, v)
    );
    switchRow (
      "Allow root/shell callers", "Let adb and root call the bridge", allowShell
    );

    section ("API");
    ImageView permChevron = new ImageView (this);
    permChevron.setImageDrawable (AppIcons.chevronRight (this, pal.hint));
    icons.add (permChevron);
    cardRow (
      "API permissions",
      "Apps allowed to use the bridge",
      permChevron,
      () -> startActivity (new Intent (this, PermissionsActivity.class))
    );

    section ("WhatsApp");
    buttonRow (appInfoButton, launch);

    finishLayout (true);

    new Thread (() -> {
      boolean root = hasRoot ();
      rootAvailable = root;
      runOnUiThread (
        ()
          -> appInfoButton.setText (
            root ? "Force stop WhatsApp" : "WhatsApp app info"
          )
      );
    }, "wap-root").start ();

    XposedService s = MainActivity.shared;
    if (s != null)
      load (s);
    XposedServiceHelper.registerListener (this);
  }

  @Override
  protected void applyTheme () {
    super.applyTheme ();
    if (amoled != null) {
      // AMOLED only makes sense on a dark background
      boolean dark = pal.dark;
      amoled.setEnabled (dark);
      if (amoledRow != null)
        amoledRow.setAlpha (dark ? 1f : 0.5f);
    }
  }

  private void load (XposedService s) {
    service = s;
    SharedPreferences p = s.getRemotePreferences (GROUP);
    runOnUiThread (() -> {
      loading = true;
      enabled.setChecked (p.getBoolean ("enabled", true));
      smali.setText (p.getString ("smali", DEF_SMALI));
      logMax.set (
        Settings.getInt (p, Settings.KEY_LOG_MAX, Settings.DEF_LOG_MAX, 10, 500)
      );
      logChars.set (Settings.getInt (
        p, Settings.KEY_LOG_CHARS, Settings.DEF_LOG_CHARS, 100, 1000
      ));
      bridgeTtl.set (
        Settings.getInt (p, Bridge.KEY_TTL, Bridge.DEF_TTL, 1, 1440)
      );
      bridgeRate.set (Settings.getInt (
        p, Settings.KEY_BRIDGE_RATE, Settings.DEF_BRIDGE_RATE, 0, 60
      ));
      contactLimit.set (Settings.getInt (
        p, Settings.KEY_CONTACT_LIMIT, Settings.DEF_CONTACT_LIMIT, 10, 200
      ));
      readLimit.set (Settings.getInt (
        p, Settings.KEY_READ_LIMIT, Settings.DEF_READ_LIMIT, 5, 100
      ));
      cacheMinutes.set (Settings.getInt (
        p, Settings.KEY_CACHE_MINUTES, Settings.DEF_CACHE_MINUTES, 0, 60
      ));
      queryTimeout.set (Settings.getInt (
        p, Settings.KEY_QUERY_TIMEOUT, Settings.DEF_QUERY_TIMEOUT, 1, 30
      ));
      readyTtl.set (Settings.getInt (
        p, Settings.KEY_READY_TTL, Settings.DEF_READY_TTL, 5, 120
      ));
      warmup.set (
        Settings.getInt (p, Settings.KEY_WARMUP, Settings.DEF_WARMUP, 1, 15)
      );
      allowShell.setChecked (
        Settings.getBool (p, Settings.KEY_ALLOW_SHELL, Settings.DEF_ALLOW_SHELL)
      );
      loading = false;
    });
  }

  @Override
  public void onServiceBind (XposedService s) {
    load (s);
  }

  @Override
  public void onServiceDied (XposedService s) {
    service = null;
  }

  private void writeInt (String key, int value) {
    XposedService s = service;
    if (s == null)
      return;
    s.getRemotePreferences (GROUP).edit ().putInt (key, value).apply ();
  }

  private void writeBool (String key, boolean value) {
    XposedService s = service;
    if (s == null)
      return;
    s.getRemotePreferences (GROUP).edit ().putBoolean (key, value).apply ();
  }

  private void writeString (String key, String value) {
    XposedService s = service;
    if (s == null)
      return;
    s.getRemotePreferences (GROUP).edit ().putString (key, value).apply ();
  }

  private void bindText (EditText e, String key) {
    e.addTextChangedListener (new TextWatcher () {
      @Override
      public void beforeTextChanged (
        CharSequence s, int start, int count, int after
      ) {}

      @Override
      public void onTextChanged (
        CharSequence s, int start, int before, int count
      ) {}

      @Override
      public void afterTextChanged (Editable s) {
        if (loading)
          return;
        writeString (key, s.toString ());
      }
    });
  }

  private void parseAndApply () {
    String raw = smali.getText ().toString ().trim ();
    Matcher m = SMALI.matcher (raw);
    if (!m.matches ()) {
      toast ("Couldn't parse smali");
      return;
    }

    String clsName = m.group (1).replace ('/', '.');
    String methodName = m.group (2);
    List<String> params = splitParams (m.group (3));

    // the hook matches exactly one object parameter
    String pclsName = null;
    if (params.size () == 1) {
      String p = params.get (0);
      if (p.length () > 2 && p.startsWith ("L") && p.endsWith (";")) {
        pclsName = p.substring (1, p.length () - 1).replace ('/', '.');
      }
    }
    if (pclsName == null) {
      toast ("Needs exactly one object parameter");
      return;
    }

    XposedService s = service;
    if (s == null) {
      toast ("Module inactive, not saved");
      return;
    }

    s.getRemotePreferences (GROUP)
      .edit ()
      .putString ("class", clsName)
      .putString ("pclass", pclsName)
      .putString ("method", methodName)
      .putString ("smali", raw)
      .apply ();

    toast ("Matches: force-stop WhatsApp to try");
  }

  // scans the installed WhatsApp APK and fills the field with the best
  // candidate
  private void searchAndApply () {
    toast ("Searching WhatsApp...");
    new Thread (() -> {
      try {
        ApplicationInfo ai =
          getPackageManager ().getApplicationInfo (WHATSAPP, 0);
        List<String> paths = new ArrayList<> ();
        if (ai.sourceDir != null)
          paths.add (ai.sourceDir);
        if (ai.splitSourceDirs != null)
          Collections.addAll (paths, ai.splitSourceDirs);

        Dex.Result result = Dex.find (paths);
        runOnUiThread (() -> {
          if (result.ref == null) {
            StringBuilder sb =
              new StringBuilder ("Not working: ").append (result.error);
            if (!result.candidates.isEmpty ()) {
              sb.append (" | candidates:");
              for (Dex.Ref r : result.candidates)
                sb.append (' ').append (r.smali ());
            }
            sb.append (" | apks: ").append (result.paths);
            toast (sb.toString ());
            return;
          }
          smali.setText (result.ref.smali ());
          parseAndApply ();
        });
      } catch (Throwable t) {
        runOnUiThread (
          ()
            -> toast (
              "Not working: " + t.getClass ().getSimpleName () + ": "
              + t.getMessage ()
            )
        );
      }
    }, "wap-search").start ();
  }

  private static List<String> splitParams (String params) {
    List<String> types = new ArrayList<> ();
    int i = 0;
    while (i < params.length ()) {
      int start = i;
      while (i < params.length () && params.charAt (i) == '[') i++;
      if (i >= params.length ())
        break;
      char c = params.charAt (i);
      if (c == 'L') {
        int end = params.indexOf (';', i);
        if (end < 0)
          break;
        types.add (params.substring (start, end + 1));
        i = end + 1;
      } else {
        types.add (params.substring (start, i + 1));
        i++;
      }
    }
    return types;
  }

  private void onAppInfoClick () {
    if (rootAvailable)
      forceStopWhatsApp ();
    else
      openAppInfo ();
  }

  private boolean hasRoot () {
    try {
      Process p = new ProcessBuilder ("su", "-c", "id")
                    .redirectErrorStream (true)
                    .start ();
      if (p.waitFor (5, TimeUnit.SECONDS)) {
        return p.exitValue () == 0;
      }
      p.destroy ();
    } catch (Throwable ignored) {
      // no root
    }
    return false;
  }

  private void forceStopWhatsApp () {
    new Thread (() -> {
      boolean stopped = false;
      try {
        Process p = new ProcessBuilder ("su", "-c", "am force-stop " + WHATSAPP)
                      .redirectErrorStream (true)
                      .start ();
        if (p.waitFor (5, TimeUnit.SECONDS)) {
          stopped = p.exitValue () == 0;
        } else {
          p.destroy ();
        }
      } catch (Throwable ignored) {
        // no root
      }
      boolean ok = stopped;
      runOnUiThread (
        ()
          -> toast (
            ok ? "WhatsApp force-stopped" : "Couldn't force-stop WhatsApp"
          )
      );
    }, "wap-force-stop").start ();
  }

  private void openAppInfo () {
    Intent i = new Intent (
      android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.parse ("package:" + WHATSAPP)
    );
    try {
      startActivity (i);
    } catch (ActivityNotFoundException e) {
      toast ("Couldn't open app info");
    }
  }

  private void openWhatsApp () {
    Intent i = getPackageManager ().getLaunchIntentForPackage (WHATSAPP);
    if (i == null) {
      toast ("WhatsApp not installed");
      return;
    }
    try {
      startActivity (i);
    } catch (ActivityNotFoundException e) {
      toast ("WhatsApp not installed");
    }
  }

  private void toast (String text) {
    Toast.makeText (this, text, Toast.LENGTH_SHORT).show ();
  }
}
