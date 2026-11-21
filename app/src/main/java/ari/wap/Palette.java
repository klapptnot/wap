package ari.wap;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.os.Build;

// colors used by every screen
final class Palette {
    private static final int BG_LIGHT = 0xFFFFFFFF;
    private static final int BG_DARK = 0xFF16161B;
    private static final int BG_AMOLED = 0xFF000000;

    private static final int TEXT_LIGHT = 0xFF1A1A1A;
    private static final int TEXT_DARK = 0xFFEDEDED;
    private static final int HINT_LIGHT = 0xFF6B6B6B;
    private static final int HINT_DARK = 0xFF9A9AA0;

    // fixed accents, used when Material You colors are off
    private static final int ACCENT_DARK = 0xFF210B4F;
    private static final int ACCENT_LIGHT = 0xFFB59FF0;

    final boolean dark;
    final int bg;
    final int text;
    final int hint;
    final int accent;
    // accent for small marks (checks, outlines), lifted where the fixed dark accent vanishes
    final int mark;

    private Palette(boolean dark, int bg, int text, int hint, int accent, int mark) {
        this.dark = dark;
        this.bg = bg;
        this.text = text;
        this.hint = hint;
        this.accent = accent;
        this.mark = mark;
    }

    static Palette resolve(Context c, boolean dynamic, boolean amoled) {
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean dark = mode == Configuration.UI_MODE_NIGHT_YES;
        dynamic = dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S;

        int bg, text, hint, accent;
        if (dynamic) {
            // background is a tinted Monet shade, so the accent sits on its own hue
            bg = sys(c, dark ? android.R.color.system_accent2_900
                    : android.R.color.system_accent2_50, dark ? BG_DARK : BG_LIGHT);
            text = sys(c, dark ? android.R.color.system_on_surface_dark
                    : android.R.color.system_on_surface_light, dark ? TEXT_DARK : TEXT_LIGHT);
            accent = sys(c, dark ? android.R.color.system_primary_dark
                    : android.R.color.system_primary_light,
                    dark ? ACCENT_DARK : ACCENT_LIGHT);
        } else {
            bg = dark ? BG_DARK : BG_LIGHT;
            text = dark ? TEXT_DARK : TEXT_LIGHT;
            accent = dark ? ACCENT_DARK : ACCENT_LIGHT;
        }
        if (dark && amoled) bg = BG_AMOLED;

        // Monet's on-surface-variant sits too close to the text, so mix the hint from text and bg
        hint = dynamic ? blend(bg, text, 0.6f) : (dark ? HINT_DARK : HINT_LIGHT);

        int mark = (dark && !dynamic) ? ACCENT_LIGHT : accent;
        return new Palette(dark, bg, text, hint, accent, mark);
    }

    // t = 0 gives a, t = 1 gives b
    private static int blend(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    // near-black or white, whichever reads better on the given color
    static int contrast(int c) {
        double l = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
        return l > 0.6 ? 0xFF1A1A1A : 0xFFFFFFFF;
    }

    private static int sys(Context c, int resId, int fallback) {
        try {
            return c.getResources().getColor(resId, c.getTheme());
        } catch (Resources.NotFoundException e) {
            return fallback;
        }
    }
}
