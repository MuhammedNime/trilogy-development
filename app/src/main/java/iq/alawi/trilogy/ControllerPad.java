package iq.alawi.trilogy;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** On-screen game controls and editable layout. */
final class ControllerPad extends View {
    interface Listener {
        String localize(String arabic, String english);

        int currentMask();

        boolean finishAvailable();

        boolean finishMoveActive();

        boolean isEditingLayout();

        void onMaskChanged(int mask);

        void onQuickSave();

        void onQuickLoad();

        void onOpenMenu();

        void onFinishButton();

        void onSaveLayout();
    }

    private static final float[] DEFAULT_X = {0.145f, 0.942f, 0.854f, 0.766f, 0.942f, 0.854f, 0.766f, 0.5f, 0.063f, 0.937f, 0.5f, 0.675f, 0.676f, 0.5f};
    private static final float[] DEFAULT_Y = {0.705f, 0.765f, 0.81f, 0.84f, 0.57f, 0.615f, 0.645f, 0.89f, 0.115f, 0.115f, 0.1f, 0.81f, 0.61f, 0.32f};
    private static final int[] BUTTON_BITS = {0, 256, 1, 2, 2048, 512, 1024, 8, 0, 0, 0, 1056, 0, 0};

    private final Listener listener;
    private final float[] x = DEFAULT_X.clone();
    private final float[] y = DEFAULT_Y.clone();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int drag = -1;
    private float radius;
    private float scale;
    private float opacity;
    private boolean faceLeft;

    ControllerPad(Context context, SharedPreferences preferences, Listener listener) {
        super(context);
        this.listener = listener;
        this.scale = clamp(preferences.getFloat("buttonScale", 1.0f), 0.65f, 1.75f);
        this.opacity = clamp(preferences.getFloat("buttonOpacity", 0.82f), 0.3f, 1.0f);
        for (int i = 0; i < this.x.length; i++) {
            this.x[i] = preferences.getFloat("x" + i, this.x[i]);
            this.y[i] = preferences.getFloat("y" + i, this.y[i]);
        }
        this.paint.setTypeface(Typeface.DEFAULT_BOLD);
        this.paint.setTextAlign(Paint.Align.CENTER);
        refreshAccessibilityDescription();
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void refreshAccessibilityDescription() {
        setContentDescription(this.listener.localize(
                "أزرار لمس: الاتجاهات، A وB وC وX وY وZ، بدء، لكمة علوية، ركلة خلفية، فنش، حفظ، تحميل والقائمة. يمكن تكبيرها وتغيير أماكنها من الإعدادات.",
                "Touch controls: directions, A, B, C, X, Y, Z, Start, uppercut, back kick, finish, save, load, and menu. Change their size and positions in settings."));
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    void reset() {
        System.arraycopy(DEFAULT_X, 0, this.x, 0, this.x.length);
        System.arraycopy(DEFAULT_Y, 0, this.y, 0, this.y.length);
        invalidate();
    }

    void writeLayout(SharedPreferences.Editor editor) {
        for (int i = 0; i < this.x.length; i++) {
            editor.putFloat("x" + i, this.x[i]).putFloat("y" + i, this.y[i]);
        }
    }

    float scale() {
        return this.scale;
    }

    void setScale(float scale) {
        this.scale = clamp(scale, 0.65f, 1.75f);
        invalidate();
    }

    float opacity() {
        return this.opacity;
    }

    void setOpacity(float opacity) {
        this.opacity = clamp(opacity, 0.3f, 1.0f);
        invalidate();
    }

    private float radiusFor(int index) {
        if (index == 0) {
            return this.radius * 2.55f;
        }
        return index == 13 ? this.radius * 1.4f : this.radius;
    }

    private float px(int index) {
        float radius = radiusFor(index);
        return Math.max(radius, Math.min(getWidth() - radius, this.x[index] * getWidth()));
    }

    private float py(int index) {
        float radius = radiusFor(index);
        return Math.max(radius, Math.min(getHeight() - radius, this.y[index] * getHeight()));
    }

    private int withOpacity(int color) {
        return Color.argb(Math.round(Color.alpha(color) * this.opacity), Color.red(color), Color.green(color), Color.blue(color));
    }

    private void circle(Canvas canvas, float cx, float cy, float radius, boolean pressed, String label, int index) {
        int fill;
        if (pressed) {
            fill = 0xeeb8ec84;
        } else if (index == 13) {
            fill = 0xeea43952;
        } else if (index >= 4 && index <= 6) {
            fill = 0xaf23527a;
        } else {
            fill = 0x990d1720;
        }
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(withOpacity(fill));
        canvas.drawCircle(cx, cy, radius, this.paint);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth(2.0f);
        this.paint.setColor(withOpacity(0xeee6c978));
        canvas.drawCircle(cx, cy, radius - 2.0f, this.paint);
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(withOpacity(0xffffeecc));
        this.paint.setTextSize(Math.min(this.radius * 0.83f, (radius * 1.6f) / Math.max(1.0f, label.length() * 0.68f)));
        canvas.drawText(label, cx, cy - ((this.paint.ascent() + this.paint.descent()) / 2.0f), this.paint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        this.radius = Math.min(getHeight() * 0.083f, getWidth() * 0.041f) * this.scale;
        if (this.radius <= 0.0f) {
            return;
        }
        String[] labels = {
                "", "C", "B", "A", "Z", "Y", "X", "START",
                this.listener.localize("حفظ", "SAVE"), this.listener.localize("تحميل", "LOAD"), "☰", "↑✦", "↶",
                this.listener.localize(this.listener.finishMoveActive() ? "فنش ✦" : "فنش", this.listener.finishMoveActive() ? "FINISH ✦" : "FINISH")
        };
        int mask = this.listener.currentMask();
        for (int i = 0; i < this.x.length; i++) {
            if (i != 13 || this.listener.finishAvailable() || this.listener.isEditingLayout()) {
                int bits = BUTTON_BITS[i];
                boolean pressed = i == this.drag || (bits != 0 && (mask & bits) == bits);
                circle(canvas, px(i), py(i), radiusFor(i), pressed, labels[i], i);
            }
        }
        float centerX = px(0);
        float centerY = py(0);
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(withOpacity(0xfff0dfbf));
        this.paint.setTextSize(this.radius * 0.86f);
        canvas.drawText("▲", centerX, centerY - (this.radius * 1.42f), this.paint);
        canvas.drawText("▼", centerX, (this.radius * 2.0f) + centerY, this.paint);
        canvas.drawText("◀", centerX - (this.radius * 1.8f), (this.radius * 0.3f) + centerY, this.paint);
        canvas.drawText("▶", (this.radius * 1.8f) + centerX, (this.radius * 0.3f) + centerY, this.paint);
        float horizontal = ((mask & 128) != 0 ? this.radius : (mask & 64) != 0 ? -this.radius : 0.0f) + centerX;
        float vertical = ((mask & 32) != 0 ? this.radius : (mask & 16) != 0 ? -this.radius : 0.0f) + centerY;
        circle(canvas, horizontal, vertical, this.radius * 0.88f, (mask & 240) != 0, "", 0);
        if (this.listener.isEditingLayout()) {
            this.paint.setColor(withOpacity(0xff315a65));
            canvas.drawRect(0.29f * getWidth(), 0.42f * getHeight(), 0.71f * getWidth(), getHeight() * 0.56f, this.paint);
            this.paint.setColor(withOpacity(0xffffffff));
            this.paint.setTextSize(this.radius * 0.56f);
            canvas.drawText(this.listener.localize("اسحب الأزرار ثم اضغط هنا للحفظ", "Drag controls, then tap here to save"), getWidth() / 2.0f, getHeight() * 0.51f, this.paint);
        }
    }

    private int hit(float x, float y) {
        for (int index = this.x.length - 1; index >= 0; index--) {
            if ((index != 13 || this.listener.finishAvailable() || this.listener.isEditingLayout())
                    && Math.hypot(x - px(index), y - py(index)) <= radiusFor(index) * 1.08f) {
                return index;
            }
        }
        return -1;
    }

    private void saveLayout() {
        this.listener.onSaveLayout();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            this.listener.onMaskChanged(0);
            this.drag = -1;
            invalidate();
            return true;
        }
        if (this.listener.isEditingLayout()) {
            float normalizedX = clamp(event.getX() / Math.max(1, getWidth()), 0.0f, 1.0f);
            float normalizedY = clamp(event.getY() / Math.max(1, getHeight()), 0.0f, 1.0f);
            if (action == MotionEvent.ACTION_DOWN) {
                if (normalizedX > 0.29f && normalizedX < 0.71f && normalizedY > 0.42f && normalizedY < 0.56f) {
                    saveLayout();
                    return true;
                }
                this.drag = hit(event.getX(), event.getY());
            } else if (action == MotionEvent.ACTION_MOVE && this.drag >= 0) {
                this.x[this.drag] = normalizedX;
                this.y[this.drag] = normalizedY;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
                this.drag = -1;
            }
            invalidate();
            return true;
        }

        int nextMask = 0;
        for (int pointer = 0; pointer < event.getPointerCount(); pointer++) {
            if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && pointer == event.getActionIndex()) {
                continue;
            }
            int index = hit(event.getX(pointer), event.getY(pointer));
            if (index < 0) {
                continue;
            }
            if (index == 0) {
                float dx = event.getX(pointer) - px(0);
                float dy = event.getY(pointer) - py(0);
                float threshold = this.radius * 0.29f;
                if (Math.abs(dx) > Math.max(threshold, Math.abs(dy) * 0.42f)) {
                    this.faceLeft = dx < 0.0f;
                    nextMask |= this.faceLeft ? 64 : 128;
                }
                if (Math.abs(dy) > Math.max(threshold, Math.abs(dx) * 0.42f)) {
                    nextMask |= dy < 0.0f ? 16 : 32;
                }
            } else if (index == 12) {
                nextMask |= (this.faceLeft ? 128 : 64) | 2048;
            } else if (index < 8 || index == 11) {
                nextMask |= BUTTON_BITS[index];
            } else if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN)
                    && pointer == event.getActionIndex()) {
                if (index == 8) {
                    this.listener.onQuickSave();
                    return true;
                }
                if (index == 9) {
                    this.listener.onQuickLoad();
                    return true;
                }
                if (index == 10) {
                    this.listener.onOpenMenu();
                    return true;
                }
                if (index == 13) {
                    if (!this.listener.finishMoveActive()) {
                        this.listener.onFinishButton();
                    }
                    return true;
                }
            }
        }
        this.listener.onMaskChanged(nextMask);
        invalidate();
        return true;
    }
}
