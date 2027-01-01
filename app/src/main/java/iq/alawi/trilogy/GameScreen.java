package iq.alawi.trilogy;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;
import android.view.View;

/** Renders the framebuffer supplied by the native core. */
final class GameScreen extends View {
    interface FrameSource {
        int render(int[] pixels);
    }

    private final FrameSource source;
    private final int[] pixels = new int[414720];
    private final Rect destination = new Rect();
    private final Paint paint = new Paint();
    private volatile int pending;
    private Bitmap bitmap;

    GameScreen(Context context, FrameSource source) {
        super(context);
        this.source = source;
        this.paint.setFilterBitmap(false);
        setBackgroundColor(0xff000000);
        setContentDescription("Game display");
    }

    void send() {
        if (this.pending != 0) {
            return;
        }
        this.pending = this.source.render(this.pixels);
        if (this.pending != 0) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int dimensions = this.pending;
        if (dimensions != 0) {
            int width = dimensions >>> 16;
            int height = dimensions & 65535;
            long pixelCount = (long) width * height;
            if (width > 0 && height > 0 && pixelCount <= this.pixels.length) {
                try {
                    if (this.bitmap == null || this.bitmap.getWidth() != width || this.bitmap.getHeight() != height) {
                        this.bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                    }
                    this.bitmap.setPixels(this.pixels, 0, width, 0, 0, width, height);
                } catch (RuntimeException error) {
                    Log.e("Arena", "Could not update game frame", error);
                }
            } else {
                Log.e("Arena", "Native core returned invalid frame dimensions: " + width + "x" + height);
            }
            this.pending = 0;
        }
        if (this.bitmap == null) {
            return;
        }
        int viewWidth = getWidth();
        int viewHeight = getHeight();
        int drawWidth = Math.min(viewWidth, (viewHeight * 4) / 3);
        int drawHeight = Math.min(viewHeight, (viewWidth * 3) / 4);
        this.destination.set(
                (viewWidth - drawWidth) / 2,
                (viewHeight - drawHeight) / 2,
                (viewWidth + drawWidth) / 2,
                (viewHeight + drawHeight) / 2);
        canvas.drawBitmap(this.bitmap, null, this.destination, this.paint);
    }
}
