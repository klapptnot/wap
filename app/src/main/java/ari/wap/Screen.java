package ari.wap;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

// shared shell for every screen: palette, header, cards and theming
public abstract class Screen extends Activity {
  protected static final String UI_PREFS = "ui";
  protected static final String GROUP = "config";

  protected SharedPreferences uiPrefs;
  protected Palette pal;
  protected LinearLayout root;
  protected LinearLayout content;

  protected final List<View> rows = new ArrayList<> ();
  protected final List<View> cards = new ArrayList<> ();
  protected final List<TextView> titles = new ArrayList<> ();
  protected final List<TextView> subs = new ArrayList<> ();
  protected final List<Switch> switches = new ArrayList<> ();
  protected final List<ImageView> icons = new ArrayList<> ();
  protected final List<Button> buttons = new ArrayList<> ();
  protected final List<EditText> fields = new ArrayList<> ();
  protected final List<SeekBar> sliders = new ArrayList<> ();
  protected final List<TextView> values = new ArrayList<> ();
  protected final List<TextView> codeBlocks = new ArrayList<> ();

  protected static final class Slider {
    final SeekBar bar;
    final TextView value;
    final int min;
    final String unit;

    Slider (SeekBar bar, TextView value, int min, String unit) {
      this.bar = bar;
      this.value = value;
      this.min = min;
      this.unit = unit;
    }

    void set (int v) {
      bar.setProgress (v - min);
      value.setText (v + unit);
    }
  }

  private LinearLayout header;
  private View contentContainer;
  private Insets bars;
  private TextView headerTitle;
  private ImageView headerBack;
  private ImageView headerEnd;
  private IntFunction<Drawable> headerEndIcon;

  @Override
  protected void onCreate (Bundle savedInstanceState) {
    super.onCreate (savedInstanceState);
    uiPrefs = getSharedPreferences (UI_PREFS, MODE_PRIVATE);
    pal = Palette.resolve (
      this,
      uiPrefs.getBoolean ("dynamic", true),
      uiPrefs.getBoolean ("amoled", false)
    );

    root = new LinearLayout (this);
    root.setOrientation (LinearLayout.VERTICAL);
    // the top bar and the content each handle their own system-bar insets
    root.setOnApplyWindowInsetsListener ((v, insets) -> {
      bars = insets.getInsets (WindowInsets.Type.systemBars ());
      applyInsets ();
      return insets;
    });

    content = new LinearLayout (this);
    content.setOrientation (LinearLayout.VERTICAL);
  }

  // title on the left, optional back chevron before it and an optional action
  // on the right
  protected void addHeader (
    String title,
    boolean back,
    IntFunction<Drawable> endIcon,
    Runnable endAction
  ) {
    header = new LinearLayout (this);
    header.setOrientation (LinearLayout.HORIZONTAL);
    header.setGravity (Gravity.CENTER_VERTICAL);
    header.setMinimumHeight (dp (56));
    header.setPadding (dp (4), 0, dp (4), 0);
    header.setBackgroundColor (pal.bg);

    if (back) {
      headerBack = new ImageView (this);
      headerBack.setImageDrawable (AppIcons.chevronLeft (this, pal.text));
      headerBack.setPadding (dp (8), dp (8), dp (8), dp (8));
      headerBack.setOnClickListener (v -> finish ());
      header.addView (
        headerBack, new LinearLayout.LayoutParams (dp (40), dp (40))
      );
    }

    headerTitle = Ui.label (this, title, 20, pal.text);
    headerTitle.setTypeface (Typeface.DEFAULT_BOLD);
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams (
      0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    );
    tp.setMargins (dp (back ? 4 : 8), 0, dp (8), 0);
    header.addView (headerTitle, tp);

    if (endIcon != null) {
      headerEndIcon = endIcon;
      headerEnd = new ImageView (this);
      headerEnd.setImageDrawable (endIcon.apply (pal.text));
      headerEnd.setPadding (dp (8), dp (8), dp (8), dp (8));
      headerEnd.setOnClickListener (v -> endAction.run ());
      header.addView (
        headerEnd, new LinearLayout.LayoutParams (dp (40), dp (40))
      );
    }

    root.addView (
      header,
      new LinearLayout.LayoutParams (
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      )
    );
  }

  // wraps the content in a scroll view when the screen can overflow
  protected void finishLayout (boolean scroll) {
    if (scroll) {
      ScrollView sv = new ScrollView (this);
      sv.setFillViewport (true);
      sv.addView (content);
      contentContainer = sv;
      root.addView (
        sv,
        new LinearLayout.LayoutParams (
          LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        )
      );
    } else {
      contentContainer = content;
      root.addView (
        content,
        new LinearLayout.LayoutParams (
          LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        )
      );
    }
    setContentView (root);
    applyTheme ();
  }

  @Override
  protected void onResume () {
    super.onResume ();
    // pick up theme changes made on another screen
    if (root != null)
      applyTheme ();
  }

  @Override
  public void onConfigurationChanged (Configuration newConfig) {
    super.onConfigurationChanged (newConfig);
    applyTheme ();
  }

  protected void applyTheme () {
    boolean dynamic = uiPrefs.getBoolean ("dynamic", true);
    boolean amoled = uiPrefs.getBoolean ("amoled", false);
    pal = Palette.resolve (this, dynamic, amoled);
    int bg = pal.bg, text = pal.text, hint = pal.hint, accent = pal.accent;

    root.setBackgroundColor (bg);
    if (header != null)
      header.setBackgroundColor (bg);
    applySystemBars (bg, pal.dark);

    if (headerTitle != null)
      headerTitle.setTextColor (text);
    if (headerBack != null)
      headerBack.setImageDrawable (AppIcons.chevronLeft (this, text));
    if (headerEnd != null && headerEndIcon != null) {
      headerEnd.setImageDrawable (headerEndIcon.apply (text));
    }

    // switch rows: soft tonal fill, accent when on
    int onAccent = Palette.contrast (accent);
    int rowFill = (text & 0x00FFFFFF) | 0x14000000;
    int rowRipple = (text & 0x00FFFFFF) | 0x22000000;
    for (View r : rows) {
      r.setBackground (new RippleDrawable (
        ColorStateList.valueOf (rowRipple), fill (rowFill), fill (0xFFFFFFFF)
      ));
      r.setPadding (dp (16), dp (8), dp (12), dp (8));
    }
    for (TextView t : titles) t.setTextColor (text);
    for (TextView d : subs) d.setTextColor (hint);

    int[][] states = {{android.R.attr.state_checked}, {}};
    ColorStateList thumb =
      new ColorStateList (states, new int[] {onAccent, hint});
    ColorStateList track = new ColorStateList (
      states, new int[] {accent, (hint & 0x00FFFFFF) | 0x66000000}
    );
    for (Switch sw : switches) {
      sw.setThumbTintList (thumb);
      sw.setTrackTintList (track);
    }

    // trailing chevrons follow the theme too
    for (ImageView iv : icons)
      iv.setImageDrawable (AppIcons.chevronRight (this, hint));

    // buttons: accent fill, text picked for contrast
    int ripple = (onAccent & 0x00FFFFFF) | 0x33000000;
    for (Button b : buttons) {
      b.setTextColor (onAccent);
      b.setStateListAnimator (null);
      b.setBackground (new RippleDrawable (
        ColorStateList.valueOf (ripple), fill (accent), fill (0xFFFFFFFF)
      ));
    }

    for (EditText e : fields) {
      e.setTextColor (text);
      e.setHintTextColor (hint);
      e.setBackground (outline (accent));
      e.setPadding (dp (12), dp (10), dp (12), dp (10));
    }

    for (View c : cards) {
      c.setBackground (fill (rowFill));
      c.setPadding (dp (16), dp (12), dp (16), dp (12));
    }
    for (SeekBar s : sliders) {
      s.setProgressTintList (ColorStateList.valueOf (accent));
      s.setThumbTintList (ColorStateList.valueOf (accent));
      s.setProgressBackgroundTintList (
        ColorStateList.valueOf ((hint & 0x00FFFFFF) | 0x33000000)
      );
    }
    for (TextView v : values) v.setTextColor (text);
    for (TextView c : codeBlocks) {
      c.setTextColor (text);
      c.setBackground (outline (hint));
      c.setPadding (dp (12), dp (10), dp (12), dp (10));
    }

    applyInsets ();
  }

  // match the system bars to the screen and pick readable icons
  private void applySystemBars (int color, boolean dark) {
    Window window = getWindow ();
    window.setStatusBarColor (color);
    window.setNavigationBarColor (color);
    View decor = window.getDecorView ();
    int flags = decor.getSystemUiVisibility ();
    if (dark) {
      flags &=
        ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
          | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    } else {
      flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
             | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    }
    decor.setSystemUiVisibility (flags);
  }

  // the top bar sits under the status bar; the content clears the navigation
  // bar
  private void applyInsets () {
    if (bars == null)
      return;
    int pad = dp (16);
    if (header != null) {
      header.setPadding (dp (4), bars.top, dp (4), 0);
      header.setMinimumHeight (dp (56) + bars.top);
    }
    if (contentContainer != null) {
      contentContainer.setPadding (pad, pad, pad, pad + bars.bottom);
    }
  }

  // title + subtitle card with one trailing view: a switch, or a chevron
  protected LinearLayout cardRow (
    String title, String sub, View end, Runnable onClick
  ) {
    LinearLayout row = buildCardRow (title, sub, end, onClick);
    content.addView (row);
    return row;
  }

  protected LinearLayout switchRow (String title, String sub, Switch sw) {
    LinearLayout row = buildCardRow (title, sub, sw, () -> {
      if (sw.isEnabled ())
        sw.toggle ();
    });
    switches.add (sw);
    content.addView (row);
    return row;
  }

  // a section heading above a group of cards
  protected void section (String title) {
    TextView t = Ui.label (this, title, 13, pal.hint);
    t.setTypeface (Typeface.DEFAULT_BOLD);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    lp.setMargins (dp (8), dp (16), dp (8), dp (4));
    content.addView (t, lp);
    subs.add (t);
  }

  // a static card with a title, optional subtitle and a body view
  protected LinearLayout card (String title, String sub, View body) {
    LinearLayout card = new LinearLayout (this);
    card.setOrientation (LinearLayout.VERTICAL);
    card.setPadding (dp (16), dp (12), dp (16), dp (12));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    lp.setMargins (dp (4), dp (4), dp (4), dp (4));
    card.setLayoutParams (lp);

    TextView t = Ui.label (this, title, 16, pal.text);
    card.addView (t);
    titles.add (t);
    if (sub != null && !sub.isEmpty ()) {
      TextView d = Ui.label (this, sub, 12, pal.hint);
      card.addView (d);
      subs.add (d);
    }
    if (body != null) {
      LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams (
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      );
      bp.topMargin = dp (8);
      card.addView (body, bp);
    }
    cards.add (card);
    content.addView (card);
    return card;
  }

  // a card with a label, a slider and a live value
  protected Slider sliderCard (
    String title,
    String sub,
    int min,
    int max,
    int value,
    String unit,
    IntConsumer onChange
  ) {
    LinearLayout body = new LinearLayout (this);
    body.setOrientation (LinearLayout.VERTICAL);

    TextView valueLabel = Ui.label (this, value + unit, 14, pal.text);
    values.add (valueLabel);

    SeekBar bar = new SeekBar (this);
    bar.setMax (max - min);
    bar.setProgress (value - min);
    sliders.add (bar);
    bar.setOnSeekBarChangeListener (new SeekBar.OnSeekBarChangeListener () {
      @Override
      public void onProgressChanged (
        SeekBar seekBar, int progress, boolean fromUser
      ) {
        int v = min + progress;
        valueLabel.setText (v + unit);
        if (fromUser)
          onChange.accept (v);
      }

      @Override
      public void onStartTrackingTouch (SeekBar seekBar) {}

      @Override
      public void onStopTrackingTouch (SeekBar seekBar) {}
    });

    body.addView (valueLabel);
    body.addView (bar);
    card (title, sub, body);
    return new Slider (bar, valueLabel, min, unit);
  }

  // a card with a label and a monospaced command block; hold for one second to
  // copy
  protected TextView commandCard (String label, String command) {
    TextView code = new TextView (this);
    code.setText (command);
    code.setTextSize (12);
    code.setTypeface (Typeface.MONOSPACE);
    code.setTextIsSelectable (false);
    code.setPadding (dp (12), dp (10), dp (12), dp (10));
    code.setBackground (outline (pal.hint));
    codeBlocks.add (code);

    code.setOnTouchListener (new View.OnTouchListener () {
      private final Handler handler = new Handler (Looper.getMainLooper ());
      private final Runnable copy = () -> {
        ClipboardManager cm =
          (ClipboardManager) getSystemService (CLIPBOARD_SERVICE);
        if (cm != null) {
          cm.setPrimaryClip (ClipData.newPlainText (label, command));
          Toast.makeText (Screen.this, "Copied", Toast.LENGTH_SHORT).show ();
        }
      };

      @Override
      public boolean onTouch (View v, MotionEvent event) {
        switch (event.getActionMasked ()) {
          case MotionEvent.ACTION_DOWN:
            handler.postDelayed (copy, 1000);
            break;
          case MotionEvent.ACTION_MOVE:
          case MotionEvent.ACTION_UP:
          case MotionEvent.ACTION_CANCEL:
            handler.removeCallbacks (copy);
            break;
        }
        return false;
      }
    });

    card (label, null, code);
    return code;
  }

  // a card with a label above a text field
  protected EditText fieldCard (String label, String hint, String def) {
    EditText e = new EditText (this);
    e.setHint (hint);
    e.setText (def);
    e.setSingleLine (true);
    e.setInputType (
      InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    );
    fields.add (e);
    card (label, null, e);
    return e;
  }

  private LinearLayout buildCardRow (
    String title, String sub, View end, Runnable onClick
  ) {
    LinearLayout row = new LinearLayout (this);
    row.setOrientation (LinearLayout.HORIZONTAL);
    row.setGravity (Gravity.CENTER_VERTICAL);
    row.setMinimumHeight (dp (56));
    row.setClickable (true);
    row.setOnClickListener (v -> onClick.run ());

    LinearLayout labels = new LinearLayout (this);
    labels.setOrientation (LinearLayout.VERTICAL);
    TextView t = Ui.label (this, title, 16, pal.text);
    TextView d = Ui.label (this, sub, 12, pal.hint);
    labels.addView (t);
    labels.addView (d);

    row.addView (
      labels,
      new LinearLayout.LayoutParams (
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
      )
    );
    row.addView (
      end,
      new LinearLayout.LayoutParams (
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      )
    );

    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    lp.setMargins (dp (4), dp (4), dp (4), dp (4));
    row.setLayoutParams (lp);

    rows.add (row);
    titles.add (t);
    subs.add (d);
    return row;
  }

  // unregistered row, for screens that paint their own background
  protected LinearLayout baseRow () {
    LinearLayout row = new LinearLayout (this);
    row.setOrientation (LinearLayout.HORIZONTAL);
    row.setGravity (Gravity.CENTER_VERTICAL);
    row.setMinimumHeight (dp (56));
    row.setClickable (true);
    row.setPadding (dp (16), dp (8), dp (12), dp (8));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    lp.setMargins (dp (4), dp (4), dp (4), dp (4));
    row.setLayoutParams (lp);
    return row;
  }

  protected EditText field (String hint, String def) {
    EditText e = new EditText (this);
    e.setHint (hint);
    e.setText (def);
    e.setSingleLine (true);
    e.setInputType (
      InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    );
    fields.add (e);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      LinearLayout.LayoutParams.MATCH_PARENT,
      LinearLayout.LayoutParams.WRAP_CONTENT
    );
    lp.setMargins (dp (4), dp (8), dp (4), dp (4));
    content.addView (e, lp);
    return e;
  }

  protected Button button (String text, Runnable onClick) {
    Button b = new Button (this);
    b.setText (text);
    b.setOnClickListener (v -> onClick.run ());
    buttons.add (b);
    return b;
  }

  protected LinearLayout buttonRow (Button a, Button b) {
    LinearLayout row = new LinearLayout (this);
    row.setOrientation (LinearLayout.HORIZONTAL);
    row.addView (a, cell ());
    if (b != null)
      row.addView (b, cell ());
    content.addView (row);
    return row;
  }

  protected LinearLayout.LayoutParams cell () {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams (
      0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
    );
    lp.setMargins (dp (4), dp (4), dp (4), dp (4));
    return lp;
  }

  protected TextView label (String text, int sp, int color) {
    return Ui.label (this, text, sp, color);
  }

  protected GradientDrawable outline (int stroke) {
    return Ui.outline (this, stroke);
  }

  protected GradientDrawable fill (int color) {
    return Ui.fill (this, color);
  }

  protected int dp (int v) {
    return Ui.dp (this, v);
  }
}
