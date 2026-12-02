package ari.wap;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class MainActivity
  extends Screen implements XposedServiceHelper.OnServiceListener {
  private static final int MSG_OK = 0xFF4CAF50;
  private static final int MSG_ERR = 0xFFF44336;
  private static final int LSPOSED_TIMEOUT = 15;
  private static final String LSPOSED_CODE = "5776733";

  private final BroadcastReceiver hookLog = new BroadcastReceiver () {
    @Override
    public void onReceive (Context context, Intent intent) {
      if (Features.ACTION_FEATURES.equals (intent.getAction ())) {
        mergeFeatures (intent.getStringExtra ("features"));
        return;
      }
      String msg = intent.getStringExtra ("msg");
      if (msg == null)
        return;
      if (msg.length () > logChars)
        msg = msg.substring (0, logChars);
      addLog (msg, intent.getIntExtra ("kind", 0));
    }
  };

  // the other screens reuse this binding
  static volatile XposedService shared;

  private volatile XposedService service;
  private boolean moduleActive;
  private LinearLayout statusRow;
  private TextView statusTitle;
  private TextView statusSub;
  private ImageView statusIcon;
  private TextView log;
  private int logHint;
  private int logText;
  private int logMax = Settings.DEF_LOG_MAX;
  private int logChars = Settings.DEF_LOG_CHARS;
  private final List<LogLine> logLines = new ArrayList<> ();

  private static final class LogLine {
    final String text;
    final int kind; // 0 neutral, 1 ok, 2 error

    LogLine (String text, int kind) {
      this.text = text;
      this.kind = kind;
    }
  }

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);

    // gear on the right opens the settings screen
    addHeader (
      "WAP",
      false,
      color
      -> AppIcons.gear (this, color),
      () -> startActivity (new Intent (this, SettingsActivity.class))
    );

    // status card: red and tappable while the module is off, green and inert
    // once it is on
    statusIcon = new ImageView (this);
    statusRow = cardRow ("Module is disabled", "", statusIcon, () -> {
      if (!moduleActive)
        openLsposed ();
    });
    statusTitle = titles.get (titles.size () - 1);
    statusSub = subs.get (subs.size () - 1);

    // features card: shaped like the switch cards, a chevron where the switch
    // sits
    ImageView chevron = new ImageView (this);
    chevron.setImageDrawable (AppIcons.chevronRight (this, pal.hint));
    icons.add (chevron);
    cardRow (
      "Features",
      "Choose which WhatsApp features are on",
      chevron,
      () -> startActivity (new Intent (this, FeaturesActivity.class))
    );

    // auto-send card: the whitelist gate lives on its own screen
    ImageView autoChevron = new ImageView (this);
    autoChevron.setImageDrawable (AppIcons.chevronRight (this, pal.hint));
    icons.add (autoChevron);
    cardRow (
      "Auto-send",
      "Whitelist-gated sends from Termux:API",
      autoChevron,
      () -> startActivity (new Intent (this, AutoSendActivity.class))
    );

    // log box: monospaced, read-only, scrolls, long press clears
    log = new TextView (this);
    log.setTextSize (13);
    log.setTypeface (Typeface.MONOSPACE);
    log.setTextIsSelectable (false);
    log.setMinHeight (dp (96));
    log.setMovementMethod (new ScrollingMovementMethod ());
    // clear on a one-second long press, but let the view keep scrolling
    log.setOnTouchListener (new View.OnTouchListener () {
      private final Handler handler = new Handler (Looper.getMainLooper ());
      private final Runnable clear = () -> {
        logLines.clear ();
        renderLog (false);
      };

      @Override
      public boolean onTouch (View v, MotionEvent event) {
        switch (event.getActionMasked ()) {
          case MotionEvent.ACTION_DOWN:
            handler.postDelayed (clear, 1000);
            break;
          case MotionEvent.ACTION_MOVE:
          case MotionEvent.ACTION_UP:
          case MotionEvent.ACTION_CANCEL:
            handler.removeCallbacks (clear);
            break;
        }
        return false;
      }
    });
    content.addView (log, logParams ());

    finishLayout (false);

    // exported, the sender is the WhatsApp process
    IntentFilter filter = new IntentFilter (Features.ACTION_LOG);
    filter.addAction (Features.ACTION_FEATURES);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver (hookLog, filter, Context.RECEIVER_EXPORTED);
    } else {
      registerReceiver (hookLog, filter);
    }

    XposedServiceHelper.registerListener (this);
  }

  @Override
  protected void onDestroy () {
    unregisterReceiver (hookLog);
    super.onDestroy ();
  }

  @Override
  protected void applyTheme () {
    super.applyTheme ();
    if (log != null) {
      log.setBackground (outline (pal.hint));
      log.setPadding (dp (12), dp (10), dp (12), dp (10));
      logHint = pal.hint;
      logText = pal.text;
      renderLog (false);
    }
    updateStatus ();
  }

  // red + tappable when the module is off, green + inert when it is on
  private void updateStatus () {
    if (pal == null || statusRow == null)
      return;
    boolean dynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                   && uiPrefs.getBoolean ("dynamic", true);
    int color;
    if (moduleActive) {
      // Monet accent with Material You, plain green otherwise
      color = dynamic ? pal.accent : MSG_OK;
    } else {
      // Material error tones with Material You, plain red otherwise
      color = dynamic ? (pal.dark ? 0xFFFFB4AB : 0xFFBA1A1A) : MSG_ERR;
    }

    statusTitle.setText (
      moduleActive ? "Module is active" : "Module is disabled"
    );
    statusSub.setText (
      moduleActive ? "Connected to LSPosed"
                   : "Tap to open LSPosed and enable it"
    );
    statusIcon.setImageDrawable (
      moduleActive ? AppIcons.check (this, color)
                   : AppIcons.chevronRight (this, color)
    );

    GradientDrawable card = fill ((color & 0x00FFFFFF) | 0x26000000);
    card.setStroke (dp (1), color);
    if (moduleActive) {
      statusRow.setBackground (card);
    } else {
      statusRow.setBackground (new RippleDrawable (
        ColorStateList.valueOf ((color & 0x00FFFFFF) | 0x33000000),
        card,
        fill (0xFFFFFFFF)
      ));
    }
    // nothing to do while it is active, so no tap and no ripple
    statusRow.setClickable (!moduleActive);
  }

  // the dialer secret code LSPosed answers to; the broadcast is protected, so
  // it needs root
  private void openLsposed () {
    addLog ("Opening LSPosed, needs root", 0);
    new Thread (() -> {
      String action = Build.VERSION.SDK_INT >= 29
                      ? "android.telephony.action.SECRET_CODE"
                      : "android.provider.Telephony.SECRET_CODE";
      String cmd = "am broadcast -a " + action + " -d android_secret_code://"
                 + LSPOSED_CODE + " android";
      try {
        Process proc = new ProcessBuilder ("su", "-c", cmd)
                         .redirectErrorStream (true)
                         .start ();
        if (!proc.waitFor (LSPOSED_TIMEOUT, TimeUnit.SECONDS)) {
          proc.destroy ();
          runOnUiThread (() -> addLog ("Not working: su timed out", 2));
          return;
        }
        int code = proc.exitValue ();
        runOnUiThread (
          ()
            -> addLog (
              code == 0 ? "LSPosed broadcast sent"
                        : "Not working: su exited with " + code,
              code == 0 ? 1 : 2
            )
        );
      } catch (Exception e) {
        runOnUiThread (
          ()
            -> addLog (
              "Not working: no root, open LSPosed from the dialer code", 2
            )
        );
      }
    }).start ();
  }

  private void renderLog (boolean toEnd) {
    SpannableStringBuilder sb = new SpannableStringBuilder ();
    if (logLines.isEmpty ()) {
      sb.append ("log empty");
      sb.setSpan (new ForegroundColorSpan (logHint), 0, sb.length (), 0);
    } else {
      for (int i = 0; i < logLines.size (); i++) {
        LogLine l = logLines.get (i);
        int start = sb.length ();
        sb.append (l.text);
        sb.setSpan (
          new ForegroundColorSpan (
            l.kind == 1   ? MSG_OK
            : l.kind == 2 ? MSG_ERR
                          : logText
          ),
          start,
          sb.length (),
          0
        );
        if (i < logLines.size () - 1)
          sb.append ('\n');
      }
    }
    log.setText (sb);
    if (toEnd)
      log.post (this::scrollLogToEnd);
  }

  private void scrollLogToEnd () {
    Layout l = log.getLayout ();
    if (l == null)
      return;
    int visible = log.getHeight () - log.getTotalPaddingTop ()
                - log.getTotalPaddingBottom ();
    log.scrollTo (0, Math.max (0, l.getLineTop (l.getLineCount ()) - visible));
  }

  private LinearLayout.LayoutParams logParams () {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
    );
    lp.setMargins (dp (4), dp (8), dp (4), dp (4));
    return lp;
  }

  // new members join the discovered list, and the enabled list too if "enable
  // by default" is on
  private void mergeFeatures (String incoming) {
    XposedService s = service;
    if (incoming == null || s == null) {
      addLog (
        "Not working: features reported but module inactive, not saved", 2
      );
      return;
    }
    SharedPreferences p = s.getRemotePreferences (GROUP);
    Map<String, Features.Entry> known =
      Features.parseDiscovered (p.getString (Features.KEY_DISCOVERED, ""));
    Set<String> on = Features.parseNames (
      p.getString (Features.KEY_ENABLED, Features.DEF_ENABLED)
    );
    boolean byDefault = p.getBoolean (Features.KEY_DEFAULT, false);

    int added = 0;
    for (Features.Entry e : Features.parseDiscovered (incoming).values ()) {
      if (!known.containsKey (e.name)) {
        added++;
        if (byDefault)
          on.add (e.name);
      }
      known.put (e.name, e);
    }

    String disc = Features.encodeDiscovered (known.values ());
    String en = Features.encodeNames (on);
    p.edit ()
      .putString (Features.KEY_DISCOVERED, disc)
      .putString (Features.KEY_ENABLED, en)
      .apply ();
    addLog ("features: " + known.size () + " discovered, " + added + " new", 1);
  }

  private void setMessage (String text, boolean ok) {
    addLog (text, ok ? 1 : 2);
  }

  private void addLog (String text, int kind) {
    String stamp = new SimpleDateFormat ("HH:mm:ss", Locale.getDefault ())
                     .format (new Date ());
    logLines.add (new LogLine (stamp + " " + text, kind));
    while (logLines.size () > logMax) logLines.remove (0);
    renderLog (true);
  }

  @Override
  protected void onResume () {
    XposedService s = service;
    if (s != null)
      reloadSettings (s.getRemotePreferences (GROUP));
    super.onResume ();
  }

  private void reloadSettings (SharedPreferences p) {
    logMax =
      Settings.getInt (p, Settings.KEY_LOG_MAX, Settings.DEF_LOG_MAX, 10, 500);
    logChars = Settings.getInt (
      p, Settings.KEY_LOG_CHARS, Settings.DEF_LOG_CHARS, 100, 1000
    );
  }

  @Override
  public void onServiceBind (XposedService s) {
    service = s;
    shared = s;
    reloadSettings (s.getRemotePreferences (GROUP));
    runOnUiThread (() -> {
      moduleActive = true;
      updateStatus ();
      setMessage ("Working: module active, config loaded", true);
    });
  }

  @Override
  public void onServiceDied (XposedService s) {
    service = null;
    shared = null;
    runOnUiThread (() -> {
      moduleActive = false;
      updateStatus ();
      setMessage ("Not working: module inactive", false);
    });
  }
}
