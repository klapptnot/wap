package ari.wap;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

// vector icons drawn from 24dp paths, tinted per call
final class AppIcons {
  private AppIcons () {}

  // trailing right chevron
  static Drawable chevronRight (Context ctx, int color) {
    Path path = new Path ();
    path.moveTo (10f, 6f);
    path.lineTo (8.59f, 7.41f);
    path.lineTo (13.17f, 12f);
    path.lineTo (8.59f, 16.59f);
    path.lineTo (10f, 18f);
    path.lineTo (16f, 12f);
    path.close ();
    return pathDrawable (ctx, path, color);
  }

  // leading left chevron, used as the back action
  static Drawable chevronLeft (Context ctx, int color) {
    Path path = new Path ();
    path.moveTo (14f, 6f);
    path.lineTo (15.41f, 7.41f);
    path.lineTo (10.83f, 12f);
    path.lineTo (15.41f, 16.59f);
    path.lineTo (14f, 18f);
    path.lineTo (8f, 12f);
    path.close ();
    return pathDrawable (ctx, path, color);
  }

  // trailing check mark, same 24dp grid
  static Drawable check (Context ctx, int color) {
    Path path = new Path ();
    path.moveTo (9f, 16.17f);
    path.lineTo (4.83f, 12f);
    path.lineTo (3.41f, 13.41f);
    path.lineTo (9f, 19f);
    path.lineTo (21f, 7f);
    path.lineTo (19.59f, 5.59f);
    path.close ();
    return pathDrawable (ctx, path, color);
  }

  // house, used by the home tab
  static Drawable home (Context ctx, int color) {
    Path path = new Path ();
    path.moveTo (10f, 20f);
    path.lineTo (10f, 14f);
    path.lineTo (14f, 14f);
    path.lineTo (14f, 20f);
    path.lineTo (19f, 20f);
    path.lineTo (19f, 12f);
    path.lineTo (22f, 12f);
    path.lineTo (12f, 3f);
    path.lineTo (2f, 12f);
    path.lineTo (5f, 12f);
    path.lineTo (5f, 20f);
    path.close ();
    return pathDrawable (ctx, path, color);
  }

  // settings gear drawn from a 24dp path, with a bored center hole
  static Drawable gear (Context ctx, int color) {
    Path path = gearPath ();
    path.addCircle (12f, 12f, 3.6f, Path.Direction.CCW);
    return pathDrawable (ctx, path, color);
  }

  // the same gear with an f cut out of the center
  static Drawable features (Context ctx, int color) {
    Path path = gearPath ();
    Path f = new Path ();
    f.addRect (11f, 7f, 13f, 17f, Path.Direction.CW);
    f.addRect (9f, 7f, 15f, 9f, Path.Direction.CW);
    f.addRect (10f, 11f, 14f, 13f, Path.Direction.CW);
    path.addPath (f);
    return pathDrawable (ctx, path, color);
  }

  // three nodes with arrows from the middle node to the other two
  static Drawable share (Context ctx, int color) {
    final int size = dp (ctx, 24);
    Paint fill = new Paint (Paint.ANTI_ALIAS_FLAG);
    fill.setColor (color);
    fill.setStyle (Paint.Style.FILL);
    Paint stroke = new Paint (Paint.ANTI_ALIAS_FLAG);
    stroke.setColor (color);
    stroke.setStyle (Paint.Style.STROKE);
    stroke.setStrokeWidth (1.6f);
    stroke.setStrokeCap (Paint.Cap.ROUND);
    return new Drawable () {
      @Override
      public void draw (Canvas c) {
        Rect b = getBounds ();
        float scale = Math.min (b.width (), b.height ()) / 24f;
        c.save ();
        c.translate (b.left, b.top);
        c.scale (scale, scale);
        c.drawCircle (6f, 12f, 2f, fill);
        c.drawCircle (18f, 6f, 2f, fill);
        c.drawCircle (18f, 18f, 2f, fill);
        arrow (c, fill, stroke, 6f, 12f, 18f, 6f);
        arrow (c, fill, stroke, 6f, 12f, 18f, 18f);
        c.restore ();
      }

      @Override
      public int getIntrinsicWidth () {
        return size;
      }

      @Override
      public int getIntrinsicHeight () {
        return size;
      }

      @Override
      public void setAlpha (int a) {
        fill.setAlpha (a);
        stroke.setAlpha (a);
      }

      @Override
      public void setColorFilter (ColorFilter cf) {
        fill.setColorFilter (cf);
        stroke.setColorFilter (cf);
      }

      @Override
      public int getOpacity () {
        return PixelFormat.TRANSLUCENT;
      }
    };
  }

  private static Path gearPath () {
    Path path = new Path ();
    path.setFillType (Path.FillType.EVEN_ODD);
    path.moveTo (19.14f, 12.94f);
    path.cubicTo (19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f);
    path.cubicTo (19.2f, 11.67f, 19.18f, 11.36f, 19.13f, 11.06f);
    path.lineTo (21.16f, 9.48f);
    path.cubicTo (21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f);
    path.lineTo (19.36f, 5.55f);
    path.cubicTo (19.24f, 5.35f, 18.99f, 5.27f, 18.78f, 5.35f);
    path.lineTo (16.39f, 6.31f);
    path.cubicTo (15.89f, 5.93f, 15.35f, 5.61f, 14.76f, 5.37f);
    path.lineTo (14.4f, 2.81f);
    path.cubicTo (14.36f, 2.58f, 14.16f, 2.4f, 13.93f, 2.4f);
    path.lineTo (10.09f, 2.4f);
    path.cubicTo (9.86f, 2.4f, 9.66f, 2.58f, 9.62f, 2.81f);
    path.lineTo (9.26f, 5.37f);
    path.cubicTo (8.67f, 5.61f, 8.13f, 5.93f, 7.63f, 6.31f);
    path.lineTo (5.24f, 5.35f);
    path.cubicTo (5.03f, 5.27f, 4.78f, 5.35f, 4.66f, 5.55f);
    path.lineTo (2.74f, 8.87f);
    path.cubicTo (2.62f, 9.08f, 2.68f, 9.34f, 2.86f, 9.48f);
    path.lineTo (4.89f, 11.06f);
    path.cubicTo (4.84f, 11.36f, 4.8f, 11.68f, 4.8f, 12f);
    path.cubicTo (4.8f, 12.32f, 4.84f, 12.64f, 4.89f, 12.94f);
    path.lineTo (2.86f, 14.52f);
    path.cubicTo (2.68f, 14.66f, 2.63f, 14.93f, 2.74f, 15.13f);
    path.lineTo (4.66f, 18.45f);
    path.cubicTo (4.78f, 18.65f, 5.03f, 18.73f, 5.24f, 18.65f);
    path.lineTo (7.63f, 17.69f);
    path.cubicTo (8.13f, 18.07f, 8.67f, 18.39f, 9.26f, 18.63f);
    path.lineTo (9.62f, 21.19f);
    path.cubicTo (9.66f, 21.42f, 9.86f, 21.6f, 10.09f, 21.6f);
    path.lineTo (13.93f, 21.6f);
    path.cubicTo (14.16f, 21.6f, 14.36f, 21.42f, 14.4f, 21.19f);
    path.lineTo (14.76f, 18.63f);
    path.cubicTo (15.35f, 18.39f, 15.89f, 18.07f, 16.39f, 17.69f);
    path.lineTo (18.78f, 18.65f);
    path.cubicTo (18.99f, 18.73f, 19.24f, 18.65f, 19.36f, 18.45f);
    path.lineTo (21.28f, 15.13f);
    path.cubicTo (21.39f, 14.92f, 21.34f, 14.66f, 21.16f, 14.52f);
    path.lineTo (19.14f, 12.94f);
    path.close ();
    return path;
  }

  private static void arrow (
    Canvas c, Paint fill, Paint stroke, float ax, float ay, float bx, float by
  ) {
    float dx = bx - ax;
    float dy = by - ay;
    float len = (float) Math.hypot (dx, dy);
    if (len == 0)
      return;
    float ux = dx / len;
    float uy = dy / len;
    float tipX = bx - ux * 2.2f;
    float tipY = by - uy * 2.2f;
    float baseX = tipX - ux * 3.0f;
    float baseY = tipY - uy * 3.0f;
    float startX = ax + ux * 2.0f;
    float startY = ay + uy * 2.0f;
    c.drawLine (startX, startY, baseX, baseY, stroke);
    float px = -uy * 1.6f;
    float py = ux * 1.6f;
    Path head = new Path ();
    head.moveTo (tipX, tipY);
    head.lineTo (baseX + px, baseY + py);
    head.lineTo (baseX - px, baseY - py);
    head.close ();
    c.drawPath (head, fill);
  }

  // a 24-unit path scaled into whatever bounds the ImageView gives it
  static Drawable pathDrawable (Context ctx, Path path, int color) {
    Paint paint = new Paint (Paint.ANTI_ALIAS_FLAG);
    paint.setColor (color);
    final int size = dp (ctx, 24);
    return new Drawable () {
      @Override
      public void draw (Canvas c) {
        Rect b = getBounds ();
        float scale = Math.min (b.width (), b.height ()) / 24f;
        c.save ();
        c.translate (b.left, b.top);
        c.scale (scale, scale);
        c.drawPath (path, paint);
        c.restore ();
      }

      // the path has no size of its own, so give the ImageView one
      @Override
      public int getIntrinsicWidth () {
        return size;
      }

      @Override
      public int getIntrinsicHeight () {
        return size;
      }

      @Override
      public void setAlpha (int a) {
        paint.setAlpha (a);
      }

      @Override
      public void setColorFilter (ColorFilter cf) {
        paint.setColorFilter (cf);
      }

      @Override
      public int getOpacity () {
        return PixelFormat.TRANSLUCENT;
      }
    };
  }

  private static int dp (Context c, int v) {
    return Math.round (v * c.getResources ().getDisplayMetrics ().density);
  }
}
