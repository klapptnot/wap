package ari.wap;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FeaturesActivity
  extends Screen implements XposedServiceHelper.OnServiceListener {
  private volatile XposedService service;
  private LinearLayout list;
  private Switch byDefault;
  private final Set<String> enabled = new LinkedHashSet<> ();

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);
    addHeader ("Features", true, null, null);

    content.addView (defaultRow ());

    list = new LinearLayout (this);
    list.setOrientation (LinearLayout.VERTICAL);
    content.addView (list);

    TextView note =
      label ("Changes apply after force-stopping WhatsApp", 12, pal.hint);
    LinearLayout.LayoutParams np = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    np.setMargins (dp (4), dp (12), dp (4), 0);
    content.addView (note, np);

    finishLayout (true);

    XposedService s = MainActivity.shared;
    if (s != null)
      load (s);
    XposedServiceHelper.registerListener (this);
  }

  // outlined in the accent with an italic description, so it reads apart from
  // the entries
  private LinearLayout defaultRow () {
    byDefault = new Switch (this);
    ColorStateList thumb = new ColorStateList (
      Ui.checkedStates (), new int[] {Palette.contrast (pal.mark), pal.hint}
    );
    ColorStateList track = new ColorStateList (
      Ui.checkedStates (), new int[] {pal.mark, Ui.alpha (pal.hint, 0x66)}
    );
    byDefault.setThumbTintList (thumb);
    byDefault.setTrackTintList (track);

    LinearLayout row = baseRow ();
    row.setBackground (outline (pal.mark));
    row.setOnClickListener (v -> byDefault.toggle ());

    TextView t = label ("Enable by default", 16, pal.text);
    TextView d = label ("New features start enabled", 12, pal.hint);
    d.setTypeface (null, Typeface.ITALIC);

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
    row.addView (byDefault);
    return row;
  }

  private LinearLayout featureRow (Features.Entry e) {
    LinearLayout row = baseRow ();
    row.setBackground (new RippleDrawable (
      ColorStateList.valueOf (Ui.alpha (pal.text, 0x22)),
      fill (Ui.alpha (pal.text, 0x14)),
      fill (0xFFFFFFFF)
    ));

    TextView name = label (e.name, 15, pal.text);
    name.setTypeface (Typeface.MONOSPACE);
    String idx = e.index >= 0 ? String.valueOf (e.index) : "?";
    TextView sub =
      label (idx + ", persists launch: " + e.persists, 12, pal.hint);

    LinearLayout labels = new LinearLayout (this);
    labels.setOrientation (LinearLayout.VERTICAL);
    labels.addView (name);
    labels.addView (sub);

    CheckBox cb = new CheckBox (this);
    cb.setButtonTintList (
      new ColorStateList (Ui.checkedStates (), new int[] {pal.mark, pal.hint})
    );
    cb.setChecked (enabled.contains (e.name));
    cb.setOnCheckedChangeListener ((v, on) -> {
      if (on)
        enabled.add (e.name);
      else
        enabled.remove (e.name);
      saveEnabled ();
    });
    row.setOnClickListener (v -> cb.toggle ());

    row.addView (
      labels,
      new LinearLayout.LayoutParams (
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
      )
    );
    row.addView (cb);
    return row;
  }

  private void saveEnabled () {
    XposedService s = service;
    if (s == null)
      return;
    s.getRemotePreferences (GROUP)
      .edit ()
      .putString (Features.KEY_ENABLED, Features.encodeNames (enabled))
      .apply ();
  }

  private void load (XposedService s) {
    service = s;
    SharedPreferences p = s.getRemotePreferences (GROUP);
    String disc = p.getString (Features.KEY_DISCOVERED, "");
    String on = p.getString (Features.KEY_ENABLED, Features.DEF_ENABLED);
    boolean def = p.getBoolean (Features.KEY_DEFAULT, false);

    runOnUiThread (() -> {
      enabled.clear ();
      enabled.addAll (Features.parseNames (on));

      byDefault.setOnCheckedChangeListener (null);
      byDefault.setChecked (def);
      byDefault.setOnCheckedChangeListener ((v, checked) -> {
        XposedService x = service;
        if (x == null)
          return;
        x.getRemotePreferences (GROUP)
          .edit ()
          .putBoolean (Features.KEY_DEFAULT, checked)
          .apply ();
      });

      list.removeAllViews ();
      List<Features.Entry> entries =
        new ArrayList<> (Features.parseDiscovered (disc).values ());
      Collections.sort (entries, (a, b) -> Integer.compare (a.index, b.index));
      if (entries.isEmpty ()) {
        list.addView (label (
          "No features discovered yet. They are reported on the hook's "
            + "first call after WhatsApp starts.",
          14,
          pal.hint
        ));
      }
      for (Features.Entry e : entries) list.addView (featureRow (e));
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
}
