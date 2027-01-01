package iq.alawi.trilogy;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/* JADX INFO: loaded from: classes.dex */
public class Arena extends Activity {
    boolean ar;
    boolean atHome;
    volatile boolean edit;
    volatile boolean fin;
    volatile int flags;
    volatile boolean inMove;
    LinearLayout list;
    volatile int mask;
    volatile boolean mute;
    Pad pad;
    View panel;
    SharedPreferences pref;
    volatile boolean quit;
    volatile boolean ready;
    FrameLayout root;
    DisplayView screen;
    volatile int slot;
    boolean started;
    Thread worker;
    volatile boolean paused = true;
    volatile boolean menu = true;
    volatile int action = -1;
    final ConcurrentLinkedQueue<Runnable> jobs = new ConcurrentLinkedQueue<>();

    native void closeCore();

    native int frame(int[] iArr);

    native int init(String str);

    /* JADX INFO: Access modifiers changed from: package-private */
    /* JADX INFO: renamed from: jump, reason: merged with bridge method [inline-methods] */
    public native void m16lambda$3$iqalawitrilogyArena(int i);

    native boolean state(String str, boolean z);

    native int step(int i, int i2, int i3, short[] sArr);

    static {
        System.loadLibrary("retro");
        System.loadLibrary("arena");
    }

    String l(String str, String str2) {
        return this.ar ? str : str2;
    }

    int dp(int i) {
        return Math.round(getResources().getDisplayMetrics().density * i);
    }

    void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(5894);
    }

    @Override // android.app.Activity, android.view.Window.Callback
    public void onWindowFocusChanged(boolean z) {
        super.onWindowFocusChanged(z);
        if (z) {
            immersive();
        }
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        immersive();
        getWindow().addFlags(128);
        SharedPreferences sharedPreferences = getSharedPreferences("arena", 0);
        this.pref = sharedPreferences;
        this.ar = sharedPreferences.getBoolean("ar", true);
        this.flags = this.pref.getInt("flags", 0);
        this.mute = this.pref.getBoolean("mute", false);
        FrameLayout frameLayout = new FrameLayout(this);
        this.root = frameLayout;
        setContentView(frameLayout);
        DisplayView displayView = new DisplayView();
        this.screen = displayView;
        this.root.addView(displayView);
        Pad pad = new Pad();
        this.pad = pad;
        this.root.addView(pad);
        home();
        Thread thread = new Thread(new Arena$$ExternalSyntheticLambda25(this));
        this.worker = thread;
        thread.start();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.paused = false;
    }

    @Override // android.app.Activity
    protected void onPause() {
        this.paused = true;
        this.mask = 0;
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.quit = true;
        try {
            this.worker.join(800L);
        } catch (Exception e) {
        }
        super.onDestroy();
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        if (this.edit) {
            saveLayout();
            return;
        }
        if (!this.menu || !this.atHome) {
            home();
        } else if (this.started) {
            play();
        } else {
            finish();
        }
    }

    /* JADX INFO: renamed from: lambda$1$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m0lambda$1$iqalawitrilogyArena(String str) {
        Toast.makeText(this, str, 0).show();
    }

    void toast(String str) {
        runOnUiThread(new Arena$$ExternalSyntheticLambda29(this, str));
    }

    class DisplayView extends View {
        Bitmap bitmap;
        final int[] data;
        final Rect dst;
        final Paint paint;
        volatile int pending;

        DisplayView() {
            super(Arena.this);
            Paint paint = new Paint();
            this.paint = paint;
            this.dst = new Rect();
            this.data = new int[414720];
            paint.setFilterBitmap(false);
            setBackgroundColor(-16777216);
        }

        void send() {
            if (this.pending == 0) {
                this.pending = Arena.this.frame(this.data);
                postInvalidateOnAnimation();
            }
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            int i = this.pending;
            if (i != 0) {
                int i2 = i >>> 16;
                int i3 = i & 65535;
                if (i2 > 0 && i3 > 0) {
                    try {
                        Bitmap bitmap = this.bitmap;
                        if (bitmap == null || bitmap.getWidth() != i2 || this.bitmap.getHeight() != i3) {
                            this.bitmap = Bitmap.createBitmap(i2, i3, Bitmap.Config.ARGB_8888);
                        }
                        this.bitmap.setPixels(this.data, 0, i2, 0, 0, i2, i3);
                    } catch (Throwable th) {
                        this.pending = 0;
                        throw th;
                    }
                }
                this.pending = 0;
            }
            if (this.bitmap == null) {
                return;
            }
            int width = getWidth();
            int height = getHeight();
            int iMin = Math.min(width, (height * 4) / 3);
            int iMin2 = Math.min(height, (width * 3) / 4);
            this.dst.set((width - iMin) / 2, (height - iMin2) / 2, (width + iMin) / 2, (height + iMin2) / 2);
            canvas.drawBitmap(this.bitmap, (Rect) null, this.dst, this.paint);
        }
    }

    static class Block {
        short[] data = new short[8192];
        int n;

        Block() {
        }
    }

    class Speaker extends Thread {
        final ArrayBlockingQueue<Block> free = new ArrayBlockingQueue<>(6);
        final ArrayBlockingQueue<Block> queue = new ArrayBlockingQueue<>(5);
        final int rate;
        volatile boolean stop;

        Speaker(int i) {
            this.rate = i;
            for (int i2 = 0; i2 < 6; i2++) {
                this.free.offer(new Block());
            }
        }

        void send(short[] sArr, int i) {
            Block blockPoll;
            if (i <= 0 || Arena.this.mute || (blockPoll = this.free.poll()) == null) {
                return;
            }
            blockPoll.n = i;
            System.arraycopy(sArr, 0, blockPoll.data, 0, i);
            if (this.queue.offer(blockPoll)) {
                return;
            }
            this.free.offer(blockPoll);
        }

        void release(AudioTrack audioTrack) {
            if (audioTrack != null) {
                try {
                    audioTrack.release();
                } catch (Exception e) {
                }
            }
        }

        /* JADX WARN: Code duplicated, block: B:77:0x00e4 A[Catch: all -> 0x00ee, TRY_ENTER, TryCatch #8 {all -> 0x00ee, blocks: (B:4:0x0007, B:6:0x000b, B:77:0x00e4, B:78:0x00e9, B:49:0x00a0, B:58:0x00b9), top: B:90:0x0007 }] */
        @Override // java.lang.Thread, java.lang.Runnable
        public void run() {
            try {
                runAudioLoop();
            } catch (Throwable throwable) {
                Log.e("Arena", "audio", throwable);
            }
        }

        private void runAudioLoop() throws Throwable {
            AudioTrack audioTrack;
            Throwable th;
            Block blockPoll;
            Throwable th2;
            Process.setThreadPriority(-16);
            loop0: while (true) {
                audioTrack = null;
                while (!this.stop && !Arena.this.quit) {
                    try {
                        try {
                            blockPoll = this.queue.poll(80L, TimeUnit.MILLISECONDS);
                            if (blockPoll != null) {
                                try {
                                    try {
                                        if (!Arena.this.paused && !Arena.this.menu && !Arena.this.mute && !Arena.this.edit) {
                                            if (audioTrack == null) {
                                                int i = this.rate;
                                                AudioTrack audioTrack2 = new AudioTrack(3, i, 12, 2, Math.max(8192, AudioTrack.getMinBufferSize(i, 12, 2)), 1);
                                                try {
                                                    if (audioTrack2.getState() != 1) {
                                                        throw new IOException("AudioTrack");
                                                    }
                                                    audioTrack = audioTrack2;
                                                } catch (Exception e) {
                                                    audioTrack = audioTrack2;
                                                    release(audioTrack);
                                                    try {
                                                        SystemClock.sleep(50L);
                                                        if (blockPoll != null) {
                                                            try {
                                                                this.free.offer(blockPoll);
                                                            } catch (Throwable th3) {
                                                                audioTrack = null;
                                                                th = th3;
                                                                release(audioTrack);
                                                                throw th;
                                                            }
                                                        }
                                                    } catch (Throwable th4) {
                                                        th = th4;
                                                        audioTrack = null;
                                                        th2 = th;
                                                        if (blockPoll != null) {
                                                            this.free.offer(blockPoll);
                                                        }
                                                        throw th2;
                                                    }
                                                } catch (Throwable th5) {
                                                    th2 = th5;
                                                    audioTrack = audioTrack2;
                                                }
                                            }
                                            if (audioTrack.getPlayState() != 3) {
                                                audioTrack.play();
                                            }
                                            int i2 = 0;
                                            while (i2 < blockPoll.n && !this.stop && !Arena.this.quit) {
                                                int iWrite = audioTrack.write(blockPoll.data, i2, blockPoll.n - i2);
                                                if (iWrite <= 0) {
                                                    throw new IOException("Audio output");
                                                }
                                                i2 += iWrite;
                                                if (blockPoll != null) {
                                                    this.free.offer(blockPoll);
                                                }
                                                throw th2;
                                            }
                                            if (blockPoll != null) {
                                                this.free.offer(blockPoll);
                                            }
                                        }
                                    } catch (Throwable th6) {
                                        th2 = th6;
                                    }
                                } catch (Exception e2) {
                                }
                            }
                            if (audioTrack != null && audioTrack.getPlayState() == 3) {
                                audioTrack.pause();
                                audioTrack.flush();
                            }
                            if (blockPoll != null) {
                                this.free.offer(blockPoll);
                            }
                        } catch (Exception e3) {
                            blockPoll = null;
                        } catch (Throwable th7) {
                            th = th7;
                            blockPoll = null;
                            th2 = th;
                        }
                    } catch (Throwable th8) {
                        th = th8;
                    }
                }
            }
            release(audioTrack);
        }
    }

    void loop() {
        Throwable th;
        Speaker speaker = null;
        boolean z = false;
        try {
            try {
                File file = new File(getFilesDir(), "classic5125.md");
                if (file.length() != 10485760) {
                    try {
                        InputStream inputStreamOpen = getAssets().open("game.bin");
                        try {
                            FileOutputStream fileOutputStream = new FileOutputStream(file);
                            try {
                                byte[] bArr = new byte[65536];
                                while (true) {
                                    int i = inputStreamOpen.read(bArr);
                                    if (i <= 0) {
                                        break;
                                    } else {
                                        fileOutputStream.write(bArr, 0, i);
                                    }
                                    if (th == null) {
                                        th = th;
                                    } else if (th != th) {
                                        try {
                                            th.addSuppressed(th);
                                        } catch (Throwable th2) {
                                            th = th2;
                                            if (th == null) {
                                                throw th;
                                            }
                                            if (th == th) {
                                                throw th;
                                            }
                                            th.addSuppressed(th);
                                            throw th;
                                        }
                                    }
                                    if (inputStreamOpen == null) {
                                        throw th;
                                    }
                                    inputStreamOpen.close();
                                    throw th;
                                }
                                fileOutputStream.close();
                                if (inputStreamOpen != null) {
                                    inputStreamOpen.close();
                                }
                            } catch (Throwable th3) {
                                th = th3;
                                try {
                                    fileOutputStream.close();
                                    throw th;
                                } catch (Throwable th4) {
                                    th = th4;
                                }
                            }
                        } catch (Throwable th5) {
                            th = th5;
                            th = null;
                        }
                    } catch (Throwable th6) {
                        th = th6;
                        th = null;
                    }
                }
                int iInit = init(file.getAbsolutePath());
                if (iInit != 0) {
                    try {
                        Speaker speaker2 = new Speaker(iInit);
                        try {
                            speaker2.start();
                            short[] sArr = new short[8192];
                            this.ready = true;
                            runOnUiThread(new Arena$$ExternalSyntheticLambda26(this));
                            long j = 0;
                            int i2 = 0;
                            while (!this.quit) {
                                if (this.paused) {
                                    Thread.sleep(40L);
                                    j = 0;
                                } else {
                                    while (true) {
                                        Runnable runnablePoll = this.jobs.poll();
                                        if (runnablePoll == null) {
                                            break;
                                        }
                                        runnablePoll.run();
                                        j = 0;
                                        i2 = 0;
                                    }
                                    if (this.menu || this.edit) {
                                        Thread.sleep(12L);
                                        j = 0;
                                    } else {
                                        int i3 = this.action;
                                        this.action = -1;
                                        int iStep = step(this.mask, this.flags, i3, sArr);
                                        if ((131072 & iStep) != 0) {
                                            i2 = 105;
                                        } else if (i2 > 0) {
                                            i2--;
                                        }
                                        boolean z2 = (iStep & 65536) != 0 || i2 > 0;
                                        boolean z3 = i2 > 0;
                                        if (this.fin != z2 || this.inMove != z3) {
                                            this.fin = z2;
                                            this.inMove = z3;
                                            this.pad.postInvalidateOnAnimation();
                                        }
                                        int i4 = iStep & 65535;
                                        speaker2.send(sArr, i4);
                                        long jNanoTime = System.nanoTime();
                                        if (j == 0 || jNanoTime - j > 80000000) {
                                            j = jNanoTime;
                                        }
                                        if (jNanoTime - j < 18000000) {
                                            this.screen.send();
                                        }
                                        j += i4 > 0 ? (((long) i4) * 500000000) / ((long) iInit) : 16700000L;
                                        long jNanoTime2 = j - System.nanoTime();
                                        if (jNanoTime2 > 0) {
                                            LockSupport.parkNanos(jNanoTime2);
                                        }
                                    }
                                }
                            }
                            speaker2.stop = true;
                        } catch (Exception e) {
                            e = e;
                            speaker = speaker2;
                            z = true;
                            Log.e("Arena", "play", e);
                            toast(String.valueOf(l("تعذّر تشغيل المحاكي", "Emulation failed")) + " " + e.getMessage());
                            if (speaker != null) {
                                speaker.stop = true;
                            }
                            if (!z) {
                                return;
                            }
                        } catch (Throwable th7) {
                            th = th7;
                            speaker = speaker2;
                            z = true;
                            if (speaker != null) {
                                speaker.stop = true;
                            }
                            if (z) {
                                closeCore();
                            }
                            throw th;
                        }
                    } catch (Exception e2) {
                        e = e2;
                    } catch (Throwable th8) {
                        th = th8;
                    }
                    closeCore();
                    return;
                }
                throw new IOException("ROM");
            } catch (Throwable th9) {
                th = th9;
            }
        } catch (Exception e3) {
            e = e3;
        }
    }

    /* JADX INFO: renamed from: lambda$2$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m5lambda$2$iqalawitrilogyArena() {
        if (this.atHome) {
            home();
        }
    }

    void play() {
        if (this.ready) {
            this.atHome = false;
            this.started = true;
            View view = this.panel;
            if (view != null) {
                this.root.removeView(view);
            }
            this.panel = null;
            this.pad.setVisibility(0);
            this.mask = 0;
            this.menu = false;
            immersive();
        }
    }

    void launch(int i) {
        if (this.ready) {
            this.jobs.add(new Arena$$ExternalSyntheticLambda28(this, i));
            play();
        }
    }

    void quick(boolean z) {
        if (this.ready) {
            this.jobs.add(new Arena$$ExternalSyntheticLambda1(this, z, new File(getFilesDir(), "temp"), new File(getFilesDir(), "classic-slot" + this.slot)));
        }
    }

    /* JADX INFO: renamed from: lambda$4$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m18lambda$4$iqalawitrilogyArena(boolean z, File file, File file2) {
        String str;
        String str2;
        boolean zState = state((z ? file : file2).getPath(), z);
        if (z && zState) {
            zState = file.renameTo(file2);
        }
        if (!zState) {
            str = "تعذّرت العملية، تحقق من خانة الحفظ";
            str2 = "Check save slot";
        } else if (z) {
            str = "تم الحفظ";
            str2 = "Saved";
        } else {
            str = "تمت الاستعادة";
            str2 = "Restored";
        }
        toast(l(str, str2));
        if (!zState || z) {
            return;
        }
        runOnUiThread(new Arena$$ExternalSyntheticLambda8(this));
    }

    void page(String str) {
        this.menu = true;
        this.mask = 0;
        this.atHome = false;
        this.pad.setVisibility(4);
        View view = this.panel;
        if (view != null) {
            this.root.removeView(view);
        }
        LinearLayout linearLayout = new LinearLayout(this);
        this.panel = linearLayout;
        linearLayout.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{-13498103, -15659500, -16448250}));
        linearLayout.setPadding(dp(12), dp(8), dp(12), dp(8));
        ImageView imageView = new ImageView(this);
        imageView.setImageResource(R.drawable.cover);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        linearLayout.addView(imageView, new LinearLayout.LayoutParams(0, -1, 0.36f));
        ScrollView scrollView = new ScrollView(this);
        linearLayout.addView(scrollView, new LinearLayout.LayoutParams(0, -1, 0.64f));
        LinearLayout linearLayout2 = new LinearLayout(this);
        this.list = linearLayout2;
        linearLayout2.setOrientation(1);
        this.list.setLayoutDirection(this.ar ? 1 : 0);
        this.list.setPadding(dp(12), 0, dp(12), dp(16));
        scrollView.addView(this.list);
        this.root.addView(linearLayout);
        label(str, 21, -15253);
    }

    void label(String str, int i, int i2) {
        TextView textView = new TextView(this);
        textView.setGravity(17);
        textView.setTextColor(i2);
        textView.setText(str);
        textView.setTextSize(i);
        textView.setPadding(6, dp(6), 6, dp(6));
        this.list.addView(textView);
    }

    void note(String str) {
        label(str, 15, -1057859);
    }

    void btn(String str, Runnable runnable) {
        Button button = new Button(this);
        button.setText(str);
        button.setAllCaps(false);
        button.setTextSize(16.0f);
        button.setTextColor(-4655);
        button.setMinHeight(dp(46));
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{-9954536, -13497589});
        gradientDrawable.setStroke(dp(1), -4950215);
        gradientDrawable.setCornerRadius(dp(7));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(1728034867), gradientDrawable, null));
        button.setOnClickListener(new Arena$$ExternalSyntheticLambda0(runnable));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(5);
        this.list.addView(button, layoutParams);
    }

    void back() {
        btn(l("القائمة الرئيسية", "Main menu"), new Arena$$ExternalSyntheticLambda17(this));
    }

    void home() {
        page("ULTIMATE MORTAL KOMBAT\nTRILOGY   •   2026");
        this.atHome = true;
        note(l("إعداد و تطوير المهندس عصام العلوي", "Prepared and developed by Eng. Issam Al Alawi"));
        if (this.started) {
            btn(l("متابعة القتال", "Resume"), new Arena$$ExternalSyntheticLambda8(this));
        }
        if (this.ready) {
            btn(l("بدء اللعبة", "Start game"), new Arena$$ExternalSyntheticLambda9(this));
            btn(l("الأسرار والمقاطع والموسيقى", "Secrets, scenes & music"), new Arena$$ExternalSyntheticLambda10(this));
            btn(l("الغش والفنش التلقائي", "Cheats & auto finish"), new Arena$$ExternalSyntheticLambda11(this));
            btn(l("الصوت والتحكم", "Audio & controls"), new Arena$$ExternalSyntheticLambda12(this));
            btn(l("الحفظ والاستعادة", "Save & restore"), new Arena$$ExternalSyntheticLambda13(this));
        } else {
            note(l("جارٍ تجهيز المحاكي…", "Starting emulator…"));
        }
        btn(this.ar ? "English" : "العربية", new Arena$$ExternalSyntheticLambda14(this));
        btn(l("الإهداء وفريق التطوير", "Dedication & credits"), new Arena$$ExternalSyntheticLambda15(this));
        btn(l("خروج", "Exit"), new Arena$$ExternalSyntheticLambda16(this));
    }

    /* JADX INFO: renamed from: lambda$9$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m19lambda$9$iqalawitrilogyArena() {
        launch(0);
    }

    /* JADX INFO: renamed from: lambda$14$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m1lambda$14$iqalawitrilogyArena() {
        this.ar = !this.ar;
        this.pref.edit().putBoolean("ar", this.ar).apply();
        home();
    }

    void extras() {
        page(l("خزنة الأسرار", "The vault"));
        note(l("هذه الاختصارات تعيد تشغيل اللعبة. احفظ مباراتك أولاً.", "These shortcuts restart the game. Save your match first."));
        btn(l("القائمة المفتوحة • الأسرار والأكواد", "Unlocked main menu"), new Arena$$ExternalSyntheticLambda2(this));
        btn(l("اختبار الصوت والموسيقى", "Sound test & music"), new Arena$$ExternalSyntheticLambda3(this));
        note(l("غيّر الرقم بالأسهم، واضغط A للتشغيل أو B لاستئناف الموسيقى. تشمل القائمة المؤثرات.", "Choose a number with the arrows. A plays sound, B resumes music. Includes effects."));
        btn(l("المقدمة السينمائية", "Opening sequence"), new Arena$$ExternalSyntheticLambda4(this));
        btn(l("خيارات اللعبة وعرض الأكواد", "Options & code demo"), new Arena$$ExternalSyntheticLambda5(this));
        btn(l("الأسرار • الوقت وشاشة الفوز", "Secrets • timer & win screen"), new Arena$$ExternalSyntheticLambda6(this));
        btn(l("أكواد الإنهاء والجوائز", "Killer codes & prizes"), new Arena$$ExternalSyntheticLambda7(this));
        back();
    }

    /* JADX INFO: renamed from: lambda$17$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m2lambda$17$iqalawitrilogyArena() {
        launch(-1);
    }

    /* JADX INFO: renamed from: lambda$18$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m3lambda$18$iqalawitrilogyArena() {
        launch(2);
    }

    /* JADX INFO: renamed from: lambda$19$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m4lambda$19$iqalawitrilogyArena() {
        launch(-2);
    }

    /* JADX INFO: renamed from: lambda$20$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m6lambda$20$iqalawitrilogyArena() {
        launch(1);
    }

    /* JADX INFO: renamed from: lambda$21$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m7lambda$21$iqalawitrilogyArena() {
        launch(3);
    }

    /* JADX INFO: renamed from: lambda$22$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m8lambda$22$iqalawitrilogyArena() {
        launch(4);
    }

    void cheats() {
        String str;
        String str2;
        String str3;
        String str4;
        String str5;
        String str6;
        page(l("خيارات القتال", "Fight modifiers"));
        if (this.ar) {
            str = "طاقة لا تنتهي";
            str2 = "الخصم يسقط بضربة";
            str3 = "وقت لا ينتهي";
            str4 = "ركض لا ينتهي";
            str5 = "فترة فنش مفتوحة";
            str6 = "فنش ١ تلقائي";
        } else {
            str = "Infinite health";
            str2 = "One-hit opponent";
            str3 = "Infinite time";
            str4 = "Infinite run";
            str5 = "Unlimited finish time";
            str6 = "Automatic Fatality 1";
        }
        String[] strArr = {str, str2, str3, str4, str5, str6};
        for (int i = 0; i < strArr.length; i++) {
            int i2 = 1 << i;
            btn(String.valueOf((this.flags & i2) > 0 ? "◆  " : "◇  ") + strArr[i], new Arena$$ExternalSyntheticLambda27(this, i2));
        }
        back();
    }

    /* JADX INFO: renamed from: lambda$23$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m9lambda$23$iqalawitrilogyArena(int i) {
        this.flags = i ^ this.flags;
        this.pref.edit().putInt("flags", this.flags).apply();
        cheats();
    }

    /* JADX INFO: renamed from: lambda$24$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m10lambda$24$iqalawitrilogyArena(int i) {
        this.slot = i;
        saves();
    }

    /* JADX INFO: renamed from: lambda$25$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m11lambda$25$iqalawitrilogyArena() {
        quick(true);
    }

    /* JADX INFO: renamed from: lambda$26$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m12lambda$26$iqalawitrilogyArena() {
        quick(false);
    }

    void saves() {
        page(l("خانات الحفظ", "Save slots"));
        int i = 0;
        while (i < 3) {
            String str = "";
            int i2 = i + 1;
            StringBuilder sbAppend = new StringBuilder(String.valueOf(this.slot == i ? "◆ " : "")).append(l("خانة ", "Slot ")).append(i2);
            if (new File(getFilesDir(), "classic-slot" + i).exists()) {
                str = "  ●";
            }
            btn(sbAppend.append(str).toString(), new Arena$$ExternalSyntheticLambda18(this, i));
            i = i2;
        }
        if (this.started) {
            btn(l("حفظ الآن", "Save now"), new Arena$$ExternalSyntheticLambda19(this));
        }
        btn(l("استعادة", "Restore"), new Arena$$ExternalSyntheticLambda20(this));
        back();
    }

    /* JADX INFO: renamed from: lambda$27$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m13lambda$27$iqalawitrilogyArena() {
        this.mute = !this.mute;
        this.pref.edit().putBoolean("mute", this.mute).apply();
        settings();
    }

    void settings() {
        String str;
        String str2;
        page(l("الصوت والتحكم", "Audio & controls"));
        note(l("↑✦ لكمة صاعدة • ↶ ركلة خلفية بحسب آخر اتجاه • يظهر الفنش عند الفوز", "↑✦ Uppercut • ↶ Back kick using last direction • Finish appears on victory"));
        if (this.mute) {
            str = "الصوت متوقف";
            str2 = "Sound off";
        } else {
            str = "الصوت يعمل";
            str2 = "Sound on";
        }
        btn(l(str, str2), new Arena$$ExternalSyntheticLambda21(this));
        btn(l("تغيير أماكن الأزرار", "Move controls"), new Arena$$ExternalSyntheticLambda22(this));
        btn(l("إعادة توزيع الأزرار الافتراضي", "Reset layout"), new Arena$$ExternalSyntheticLambda23(this));
        back();
    }

    /* JADX INFO: renamed from: lambda$28$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m14lambda$28$iqalawitrilogyArena() {
        this.edit = true;
        play();
        this.pad.invalidate();
    }

    /* JADX INFO: renamed from: lambda$29$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m15lambda$29$iqalawitrilogyArena() {
        this.pad.reset();
        saveLayout();
    }

    void saveLayout() {
        this.edit = false;
        SharedPreferences.Editor editorEdit = this.pref.edit();
        for (int i = 0; i < this.pad.x.length; i++) {
            editorEdit.putFloat("x" + i, this.pad.x[i]).putFloat("y" + i, this.pad.y[i]);
        }
        editorEdit.apply();
        settings();
    }

    void credits() {
        page(l("إهداء", "Dedication"));
        note(l("إعداد و تطوير المهندس عصام العلوي\n\nإلى كل من تقاسم مع صديق ذراع التحكّم، وحفظ حركات مقاتله المفضّل عن ظهر قلب. هذه التجربة هدية لجميع محبّي السلسلة الكلاسيكية، لتعود تلك الجولات من جديد.", "Android edition by Eng. Issam Al Alawi\nFor everyone who shared a controller with a friend and learned a favorite fighter’s moves by heart. This edition is dedicated to all fans of the classic series."));
        note("UMKT h23 • KABAL_MK\nGenesis Plus GX • Eke-Eke / Charles MacDonald");
        back();
        try {
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(getAssets().open("LICENSE.txt")));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line == null) {
                    bufferedReader.close();
                    label(sb.toString(), 12, -3355444);
                    return;
                }
                sb.append(line).append("\n");
            }
        } catch (Exception e) {
        }
    }

    void finishes() {
        String str;
        String str2;
        String str3;
        String str4;
        String str5;
        String str6;
        String str7;
        String str8;
        String str9;
        String str10;
        page(l("اختر الفنش", "Finish him"));
        if (this.ar) {
            str = "فنش ١";
            str2 = "فنش ٢";
            str3 = "الحيواني";
            str4 = "الصداقة";
            str5 = "الطفولة";
            str6 = "بروتالتي";
            str7 = "ميرسي • الرحمة";
            str8 = "فنش الحلبة";
            str9 = "فنش ٣";
            str10 = "فنش ٤";
        } else {
            str = "Fatality 1";
            str2 = "Fatality 2";
            str3 = "Animality";
            str4 = "Friendship";
            str5 = "Babality";
            str6 = "Brutality";
            str7 = "Mercy";
            str8 = "Stage fatality";
            str9 = "Fatality 3";
            str10 = "Fatality 4";
        }
        String[] strArr = {str, str2, str3, str4, str5, str6, str7, str8, str9, str10};
        for (int i = 0; i < strArr.length; i++) {
            btn(strArr[i], new Arena$$ExternalSyntheticLambda24(this, i));
        }
        btn(l("عودة", "Back"), new Arena$$ExternalSyntheticLambda8(this));
    }

    /* JADX INFO: renamed from: lambda$30$iq-alawi-trilogy-Arena, reason: not valid java name */
    /* synthetic */ void m17lambda$30$iqalawitrilogyArena(int i) {
        this.action = i;
        play();
    }

    class Pad extends View {
        int[] bits;
        int drag;
        float[] dx;
        float[] dy;
        boolean faceLeft;
        Paint p;
        float r;
        float[] x;
        float[] y;

        Pad() {
            super(Arena.this);
            float[] fArr = {0.145f, 0.942f, 0.854f, 0.766f, 0.942f, 0.854f, 0.766f, 0.5f, 0.063f, 0.937f, 0.5f, 0.675f, 0.676f, 0.5f};
            this.dx = fArr;
            this.dy = new float[]{0.705f, 0.765f, 0.81f, 0.84f, 0.57f, 0.615f, 0.645f, 0.89f, 0.115f, 0.115f, 0.1f, 0.81f, 0.61f, 0.32f};
            this.x = (float[]) fArr.clone();
            this.y = (float[]) this.dy.clone();
            this.bits = new int[]{0, 256, 1, 2, 2048, 512, 1024, 8, 0, 0, 0, 1056, 0, 0};
            this.p = new Paint(3);
            this.drag = -1;
            int i = 0;
            while (true) {
                float[] fArr2 = this.x;
                if (i >= fArr2.length) {
                    this.p.setTypeface(Typeface.DEFAULT_BOLD);
                    this.p.setTextAlign(Paint.Align.CENTER);
                    return;
                } else {
                    fArr2[i] = Arena.this.pref.getFloat("x" + i, this.x[i]);
                    this.y[i] = Arena.this.pref.getFloat("y" + i, this.y[i]);
                    i++;
                }
            }
        }

        void reset() {
            this.x = (float[]) this.dx.clone();
            this.y = (float[]) this.dy.clone();
        }

        float rad(int i) {
            float f;
            float f2;
            if (i == 0) {
                f = this.r;
                f2 = 2.55f;
            } else {
                if (i != 13) {
                    return this.r;
                }
                f = this.r;
                f2 = 1.4f;
            }
            return f * f2;
        }

        float px(int i) {
            return Math.max(rad(i), Math.min(getWidth() - rad(i), this.x[i] * getWidth()));
        }

        float py(int i) {
            return Math.max(rad(i), Math.min(getHeight() - rad(i), this.y[i] * getHeight()));
        }

        void circle(Canvas canvas, float f, float f2, float f3, boolean z, String str, int i) {
            int i2;
            this.p.setStyle(Paint.Style.FILL);
            Paint paint = this.p;
            if (z) {
                i2 = -288460764;
            } else if (i == 13) {
                i2 = -290387438;
            } else {
                i2 = (i < 4 || i > 6) ? -1727002352 : -1350168817;
            }
            paint.setColor(i2);
            canvas.drawCircle(f, f2, f3, this.p);
            this.p.setStyle(Paint.Style.STROKE);
            this.p.setStrokeWidth(2.0f);
            this.p.setColor(-285820315);
            canvas.drawCircle(f, f2, f3 - 2.0f, this.p);
            this.p.setStyle(Paint.Style.FILL);
            this.p.setColor(-4668);
            this.p.setTextSize(Math.min(this.r * 0.83f, (f3 * 1.6f) / Math.max(1.0f, str.length() * 0.68f)));
            canvas.drawText(str, f, f2 - ((this.p.ascent() + this.p.descent()) / 2.0f), this.p);
        }

        /* JADX WARN: Code duplicated, block: B:43:0x01db  */
        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            Arena arena;
            String str;
            String str2;
            boolean z;
            this.r = Math.min(getHeight() * 0.083f, getWidth() * 0.041f);
            String[] strArr = new String[14];
            strArr[0] = "";
            strArr[1] = "C";
            strArr[2] = "B";
            strArr[3] = "A";
            strArr[4] = "Z";
            strArr[5] = "Y";
            strArr[6] = "X";
            strArr[7] = "START";
            strArr[8] = Arena.this.l("حفظ", "SAVE");
            strArr[9] = Arena.this.l("تحميل", "LOAD");
            strArr[10] = "☰";
            strArr[11] = "↑✦";
            strArr[12] = "↶";
            if (Arena.this.inMove) {
                arena = Arena.this;
                str = "فنش ✦";
                str2 = "FINISH ✦";
            } else {
                arena = Arena.this;
                str = "فنش";
                str2 = "FINISH";
            }
            strArr[13] = arena.l(str, str2);
            for (int i = 0; i < this.x.length; i++) {
                if (i != 13 || Arena.this.fin || Arena.this.edit) {
                    float fPx = px(i);
                    float fPy = py(i);
                    float fRad = rad(i);
                    if (i == this.drag) {
                        z = true;
                    } else {
                        if (this.bits[i] != 0) {
                            int i2 = Arena.this.mask;
                            int i3 = this.bits[i];
                            if ((i2 & i3) == i3) {
                                z = true;
                            }
                        }
                        z = false;
                    }
                    circle(canvas, fPx, fPy, fRad, z, strArr[i], i);
                }
            }
            float fPx2 = px(0);
            float fPy2 = py(0);
            this.p.setTextSize(this.r * 0.86f);
            canvas.drawText("▲", fPx2, fPy2 - (this.r * 1.42f), this.p);
            canvas.drawText("▼", fPx2, (this.r * 2.0f) + fPy2, this.p);
            float f = this.r;
            canvas.drawText("◀", fPx2 - (f * 1.8f), (f * 0.3f) + fPy2, this.p);
            float f2 = this.r;
            canvas.drawText("▶", (1.8f * f2) + fPx2, (f2 * 0.3f) + fPy2, this.p);
            float f3 = 0.0f;
            float f4 = ((Arena.this.mask & 128) > 0 ? this.r : (Arena.this.mask & 64) > 0 ? -this.r : 0.0f) + fPx2;
            if ((Arena.this.mask & 32) > 0) {
                f3 = this.r;
            } else if ((Arena.this.mask & 16) > 0) {
                f3 = -this.r;
            }
            circle(canvas, f4, f3 + fPy2, this.r * 0.88f, (Arena.this.mask & 240) != 0, "", 0);
            if (Arena.this.edit) {
                this.p.setColor(-11660525);
                canvas.drawRect(0.29f * getWidth(), 0.42f * getHeight(), 0.71f * getWidth(), getHeight() * 0.56f, this.p);
                this.p.setColor(-1);
                this.p.setTextSize(this.r * 0.56f);
                canvas.drawText(Arena.this.l("اسحب الأزرار ثم اضغط هنا للحفظ", "Drag controls • Tap here to save"), getWidth() / 2, getHeight() * 0.51f, this.p);
            }
        }

        int hit(float f, float f2) {
            for (int length = this.x.length - 1; length >= 0; length--) {
                if ((length != 13 || Arena.this.fin || Arena.this.edit) && Math.hypot(f - px(length), f2 - py(length)) <= ((double) rad(length)) * 1.08d) {
                    return length;
                }
            }
            return -1;
        }

        @Override // android.view.View
        public boolean onTouchEvent(MotionEvent motionEvent) {
            float x;
            float y;
            int iHit;
            int i;
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 3) {
                Arena.this.mask = 0;
                this.drag = -1;
                invalidate();
                return true;
            }
            if (Arena.this.edit) {
                float x2 = motionEvent.getX() / getWidth();
                float y2 = motionEvent.getY() / getHeight();
                if (actionMasked == 0) {
                    double d = x2;
                    if (d > 0.29d && d < 0.71d) {
                        double d2 = y2;
                        if (d2 > 0.42d && d2 < 0.56d) {
                            Arena.this.saveLayout();
                            return true;
                        }
                    }
                    this.drag = hit(motionEvent.getX(), motionEvent.getY());
                }
                if (actionMasked == 2 && (i = this.drag) >= 0) {
                    this.x[i] = x2;
                    this.y[i] = y2;
                }
                if (actionMasked == 1) {
                    this.drag = -1;
                }
                invalidate();
                return true;
            }
            int i2 = 0;
            for (int i3 = 0; i3 < motionEvent.getPointerCount(); i3++) {
                if (((actionMasked != 1 && actionMasked != 6) || i3 != motionEvent.getActionIndex()) && (iHit = hit((x = motionEvent.getX(i3)), (y = motionEvent.getY(i3)))) >= 0) {
                    if (iHit == 0) {
                        float fPx = x - px(0);
                        float fPy = y - py(0);
                        float f = this.r * 0.29f;
                        if (Math.abs(fPx) > Math.max(f, Math.abs(fPy) * 0.42f)) {
                            boolean z = fPx < 0.0f;
                            this.faceLeft = z;
                            i2 |= z ? 64 : 128;
                        }
                        if (Math.abs(fPy) > Math.max(f, Math.abs(fPx) * 0.42f)) {
                            i2 |= fPy < 0.0f ? 16 : 32;
                        }
                    } else if (iHit == 12) {
                        i2 |= (this.faceLeft ? 128 : 64) | 2048;
                    } else if (iHit < 8 || iHit == 11) {
                        i2 |= this.bits[iHit];
                    } else if ((actionMasked == 0 || actionMasked == 5) && i3 == motionEvent.getActionIndex()) {
                        if (iHit == 10) {
                            Arena.this.home();
                            return true;
                        }
                        if (iHit == 13) {
                            if (!Arena.this.inMove) {
                                Arena.this.finishes();
                            }
                            return true;
                        }
                        Arena.this.quick(iHit == 8);
                    }
                }
            }
            Arena.this.mask = i2;
            invalidate();
            return true;
        }
    }
}
