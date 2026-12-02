package ari.wap;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

// small widget helpers shared by every screen
final class Ui {
  private Ui () {}

  static int dp (Context c, int v) {
    return Math.round (v * c.getResources ().getDisplayMetrics ().density);
  }

  static int alpha (int color, int a) {
    return (color & 0x00FFFFFF) | (a << 24);
  }

  static int contrast (int c) {
    return Palette.contrast (c);
  }

  static int[][] checkedStates () {
    return new int[][] {{android.R.attr.state_checked}, {}};
  }

  static TextView label (Context c, String text, int sp, int color) {
    TextView t = new TextView (c);
    t.setText (text);
    t.setTextSize (sp);
    t.setTextColor (color);
    return t;
  }

  static GradientDrawable outline (Context c, int stroke) {
    GradientDrawable d = new GradientDrawable ();
    d.setCornerRadius (dp (c, 8));
    d.setStroke (dp (c, 1), stroke);
    return d;
  }

  static GradientDrawable fill (Context c, int color) {
    GradientDrawable d = new GradientDrawable ();
    d.setCornerRadius (dp (c, 8));
    d.setColor (color);
    return d;
  }
}
