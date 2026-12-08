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

/** Renders ELORA's original uploaded Lion and Sun SVG without distorting its proportions. */
public final class ELORALionSunDrawable extends Drawable {
    private static final float ARTWORK_ASPECT_RATIO = 280f / 250f;
    private final SVG svg;

    public ELORALionSunDrawable(Context context) {
        SVG parsed = null;
        try (InputStream in = context.getAssets().open("lion-and-sun.svg")) {
            parsed = SVG.getFromInputStream(in);
        } catch (Exception ignored) {
        }
        svg = parsed;
    }

    @Override
    public void draw(Canvas canvas) {
        if (svg == null) {
            return;
        }
        Rect bounds = getBounds();
        if (bounds.isEmpty()) {
            return;
        }

        float width = bounds.width();
        float height = bounds.height();
        if (width / height > ARTWORK_ASPECT_RATIO) {
            width = height * ARTWORK_ASPECT_RATIO;
        } else {
            height = width / ARTWORK_ASPECT_RATIO;
        }

        float left = (bounds.width() - width) / 2f;
        float top = (bounds.height() - height) / 2f;
        int save = canvas.save();
        canvas.translate(bounds.left + left, bounds.top + top);
        svg.renderToCanvas(canvas, new RectF(0, 0, width, height));
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
