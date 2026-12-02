package ari.wap;

import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// per-app allowlist for the bridge; only toggles inside WAP can change it
public class PermissionsActivity
  extends Screen implements XposedServiceHelper.OnServiceListener {
  private volatile XposedService service;
  private final Set<String> allowed = new HashSet<> ();
  private LinearLayout list;

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);
    addHeader ("API permissions", true, null, null);

    section ("Apps allowed to use the bridge");
    TextView note = label (
      "Only apps enabled here can call the bridge. "
        + "Root and adb shell are controlled by the setting.",
      12,
      pal.hint
    );
    LinearLayout.LayoutParams np = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    np.setMargins (dp (4), dp (4), dp (4), dp (8));
    content.addView (note, np);

    list = new LinearLayout (this);
    list.setOrientation (LinearLayout.VERTICAL);
    content.addView (list);

    finishLayout (true);

    XposedService s = MainActivity.shared;
    if (s != null)
      load (s);
    XposedServiceHelper.registerListener (this);
  }

  private void load (XposedService s) {
    service = s;
    SharedPreferences p = s.getRemotePreferences (GROUP);
    Set<String> on = Features.parseNames (p.getString (Bridge.KEY_ALLOWED, ""));
    runOnUiThread (() -> {
      allowed.clear ();
      allowed.addAll (on);
      rows.clear ();
      titles.clear ();
      subs.clear ();
      switches.clear ();
      list.removeAllViews ();

      PackageManager pm = getPackageManager ();
      List<PackageInfo> apps = new ArrayList<> ();
      try {
        for (PackageInfo info : pm.getInstalledPackages (0)) {
          String pkg = info.packageName;
          if (pkg.equals (getPackageName ()))
            continue;
          ApplicationInfo ai = info.applicationInfo;
          boolean system =
            ai != null && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
          if (system && !allowed.contains (pkg))
            continue;
          apps.add (info);
        }
      } catch (Throwable t) {
        list.addView (label ("Couldn't list apps", 14, pal.hint));
        return;
      }

      // enabled apps first, then alphabetical
      Collections.sort (apps, (a, b) -> {
        boolean ea = allowed.contains (a.packageName);
        boolean eb = allowed.contains (b.packageName);
        if (ea != eb)
          return ea ? -1 : 1;
        return appLabel (pm, a).compareToIgnoreCase (appLabel (pm, b));
      });
      for (PackageInfo info : apps) {
        String pkg = info.packageName;
        Switch sw = new Switch (this);
        sw.setChecked (allowed.contains (pkg));
        sw.setOnCheckedChangeListener ((v, checked) -> {
          if (checked)
            allowed.add (pkg);
          else
            allowed.remove (pkg);
          save ();
        });
        list.addView (appRow (appLabel (pm, info), pkg, sw));
      }
      applyTheme ();
    });
  }

  private LinearLayout appRow (String name, String pkg, Switch sw) {
    LinearLayout row = baseRow ();
    row.setOnClickListener (v -> sw.toggle ());

    TextView t = label (name, 16, pal.text);
    TextView d = label (pkg, 12, pal.hint);
    LinearLayout labels = new LinearLayout (this);
    labels.setOrientation (LinearLayout.VERTICAL);
    labels.addView (t);
    labels.addView (d);

    row.addView (
      labels,
      new LinearLayout.LayoutParams (
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
      )
    );
    row.addView (sw);

    rows.add (row);
    titles.add (t);
    subs.add (d);
    switches.add (sw);
    return row;
  }

  private static String appLabel (PackageManager pm, PackageInfo info) {
    ApplicationInfo ai = info.applicationInfo;
    if (ai == null)
      return info.packageName;
    try {
      return pm.getApplicationLabel (ai).toString ();
    } catch (Throwable t) {
      return info.packageName;
    }
  }

  private void save () {
    XposedService s = service;
    if (s == null)
      return;
    s.getRemotePreferences (GROUP)
      .edit ()
      .putString (Bridge.KEY_ALLOWED, Features.encodeNames (allowed))
      .apply ();
  }

  @Override
  public void onServiceBind (XposedService s) {
    load (s);
  }

  @Override
  public void onServiceDied (XposedService s) {
    service = null;
  }
}
