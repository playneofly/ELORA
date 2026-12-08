package org.telegram.ui;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import com.caverock.androidsvg.SVG;
import java.io.InputStream;
/** Renders ELORA's original uploaded Lion and Sun SVG. */
public final class ELORALionSunDrawable extends Drawable {
 private final SVG svg;
 public ELORALionSunDrawable(Context context) {
  SVG parsed=null;
  try(InputStream in=context.getAssets().open("lion-and-sun.svg")){ parsed=SVG.getFromInputStream(in); }catch(Exception ignored){}
  svg=parsed;
 }
 @Override public void draw(Canvas canvas){
  if(svg==null)return;
  Rect b=getBounds(); if(b.isEmpty())return;
  int save=canvas.save(); canvas.translate(b.left,b.top);
  svg.renderToCanvas(canvas,new RectF(0,0,b.width(),b.height()));
  canvas.restoreToCount(save);
 }
 @Override public void setAlpha(int alpha){}
 @Override public void setColorFilter(ColorFilter filter){}
 @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}