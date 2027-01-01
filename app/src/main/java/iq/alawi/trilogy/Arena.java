package iq.alawi.trilogy;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.KeyEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputFilter;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Date;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;

/* JADX INFO: loaded from: classes.dex */
public class Arena extends Activity implements ControllerPad.Listener, AudioOutput.State {
    private static final long ROM_SIZE = 10_485_760L;
    private static final long MAX_SAVE_SIZE = 67_108_864L;
    private static final int REQUEST_ROM = 4201;
    private static final int REQUEST_SAVE_IMPORT = 4202;
    private static final int REQUEST_SAVE_EXPORT = 4203;
    private static final String[] GAMEPAD_PREF_KEYS = {
            "gamepadUp", "gamepadDown", "gamepadLeft", "gamepadRight",
            "gamepadA", "gamepadB", "gamepadC", "gamepadX", "gamepadY", "gamepadZ",
            "gamepadL1", "gamepadR1", "gamepadStart"
    };
    private static final int[] GAMEPAD_DEFAULT_CODES = {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_C,
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_Z,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_START
    };
    private static final int[] GAMEPAD_ACTION_BITS = {16, 32, 64, 128, 2, 1, 256, 1024, 512, 2048, 4096, 4096, 8};
    private static volatile UnsatisfiedLinkError nativeLoadFailure;

    boolean ar;
    boolean atHome;
    volatile boolean destroyed;
    volatile boolean edit;
    volatile boolean fin;
    volatile int flags;
    volatile int hardwareMask;
    volatile boolean inMove;
    LinearLayout list;
    volatile int mask;
    volatile int touchMask;
    volatile boolean mute;
    volatile float volume = 0.8f;
    ControllerPad pad;
    volatile boolean romMissing;
    volatile boolean importingRom;
    View panel;
    SharedPreferences pref;
    volatile boolean quit;
    volatile boolean ready;
    FrameLayout root;
    GameScreen screen;
    volatile int slot;
    boolean started;
    String startupError;
    String startupDiagnostic;
    volatile String pageKind = "home";
    Thread worker;
    Thread importer;
    volatile Thread saveTransfer;
    int pendingSaveTransferSlot;
    private volatile boolean workerRestartPending;
    volatile boolean paused = true;
    volatile boolean menu = true;
    volatile int action = -1;
    final ConcurrentLinkedQueue<Runnable> jobs = new ConcurrentLinkedQueue<>();
    private final HashMap<Long, Integer> hardwareKeys = new HashMap<>();
    private int hardwareFacing = 64;
    private int captureGamepadAction = -1;
    private int captureReleaseDevice;
    private int captureReleaseKey;
    private boolean captureReleasePending;

    native void closeCore();

    native int frame(int[] iArr);

    native int init(String str);

    /* JADX INFO: Access modifiers changed from: package-private */
    /* JADX INFO: renamed from: jump, reason: merged with bridge method [inline-methods] */
    public native void m16lambda$3$iqalawitrilogyArena(int i);

    native boolean state(String str, boolean z);

    native int step(int i, int i2, int i3, short[] sArr);

    static {
        try {
            System.loadLibrary("retro");
            System.loadLibrary("arena");
        } catch (UnsatisfiedLinkError error) {
            nativeLoadFailure = error;
        }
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
        this.slot = Math.max(0, Math.min(2, this.pref.getInt("slot", 0)));
        this.volume = Math.max(0.0f, Math.min(1.0f, this.pref.getFloat("volume", 0.8f)));
        FrameLayout frameLayout = new FrameLayout(this);
        this.root = frameLayout;
        setContentView(frameLayout);
        GameScreen displayView = new GameScreen(this, this::frame);
        this.screen = displayView;
        this.root.addView(displayView);
        ControllerPad pad = new ControllerPad(this, this.pref, this);
        this.pad = pad;
        this.root.addView(pad);
        home();
        startWorker();
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.paused = false;
    }

    @Override // android.app.Activity
    protected void onPause() {
        this.paused = true;
        this.captureGamepadAction = -1;
        this.captureReleasePending = false;
        clearInput();
        super.onPause();
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        this.destroyed = true;
        this.quit = true;
        clearInput();
        Thread thread = this.importer;
        if (thread != null) {
            thread.interrupt();
        }
        thread = this.saveTransfer;
        if (thread != null) {
            thread.interrupt();
        }
        thread = this.worker;
        if (thread != null) {
            thread.interrupt();
        }
        try {
            if (thread != null) {
                thread.join(1200L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        super.onDestroy();
    }

    private synchronized void startWorker() {
        if (this.destroyed) {
            return;
        }
        Thread current = this.worker;
        if (current != null && current.isAlive()) {
            if (!this.workerRestartPending) {
                this.workerRestartPending = true;
                Thread waiter = new Thread(() -> {
                    try {
                        current.join();
                    } catch (InterruptedException error) {
                        Thread.currentThread().interrupt();
                    }
                    runOnUiThread(() -> {
                        synchronized (Arena.this) {
                            Arena.this.workerRestartPending = false;
                        }
                        Arena.this.startWorker();
                    });
                }, "arena-core-restart");
                waiter.start();
            }
            return;
        }
        this.quit = false;
        Thread thread = new Thread(this::loop, "arena-core");
        this.worker = thread;
        thread.start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ROM && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importRom(data.getData());
        } else if (requestCode == REQUEST_SAVE_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importSave(data.getData(), this.pendingSaveTransferSlot);
        } else if (requestCode == REQUEST_SAVE_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            exportSave(data.getData(), this.pendingSaveTransferSlot);
        }
    }

    private void chooseRom() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQUEST_ROM);
        } catch (ActivityNotFoundException error) {
            toast(l("ما لقيت تطبيق لاختيار الملف", "No file picker is available"));
        }
    }

    private File slotFile(int slotIndex) {
        return new File(getFilesDir(), "classic-slot" + slotIndex);
    }

    private String defaultSlotName(int slotIndex) {
        return l("خانة " + (slotIndex + 1), "Slot " + (slotIndex + 1));
    }

    private String slotName(int slotIndex) {
        String value = this.pref.getString("slotName" + slotIndex, "");
        return value == null || value.trim().isEmpty() ? defaultSlotName(slotIndex) : value.trim();
    }

    private void renameSelectedSlot() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        input.setText(slotName(this.slot));
        input.setSelection(input.length());
        new AlertDialog.Builder(this)
                .setTitle(l("اسم خانة الحفظ", "Save slot name"))
                .setView(input)
                .setNegativeButton(l("إلغاء", "Cancel"), null)
                .setPositiveButton(l("حفظ الاسم", "Save name"), (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    this.pref.edit().putString("slotName" + this.slot, value).apply();
                    saves();
                })
                .show();
    }

    private void requestSaveImport() {
        if (!this.ready || this.destroyed) {
            toast(l("انتظر حتى يجهز المحاكي", "Wait for the emulator to start"));
            return;
        }
        this.pendingSaveTransferSlot = this.slot;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQUEST_SAVE_IMPORT);
        } catch (ActivityNotFoundException error) {
            toast(l("ما لقيت تطبيق لاختيار الملف", "No file picker is available"));
        }
    }

    private void requestSaveExport() {
        File save = slotFile(this.slot);
        if (!save.isFile() || save.length() == 0L) {
            toast(l("الخانة المحددة فارغة", "The selected slot is empty"));
            return;
        }
        Thread transfer = this.saveTransfer;
        if (transfer != null && transfer.isAlive()) {
            toast(l("انتظر انتهاء عملية نقل الحفظ الحالية", "Wait for the current save transfer to finish"));
            return;
        }
        this.pendingSaveTransferSlot = this.slot;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/octet-stream");
        intent.putExtra(Intent.EXTRA_TITLE, "classic-slot" + this.slot + ".state");
        try {
            startActivityForResult(intent, REQUEST_SAVE_EXPORT);
        } catch (ActivityNotFoundException error) {
            toast(l("ما لقيت تطبيق لحفظ الملف", "No file picker is available"));
        }
    }

    private synchronized boolean startSaveTransfer(Thread thread) {
        if (this.destroyed) {
            return false;
        }
        Thread current = this.saveTransfer;
        if (current != null && current.isAlive()) {
            toast(l("في عملية نقل حفظ شغّالة", "A save transfer is already running"));
            return false;
        }
        this.saveTransfer = thread;
        thread.start();
        return true;
    }

    private void importSave(Uri uri, int targetSlot) {
        if (slotFile(targetSlot).isFile()) {
            new AlertDialog.Builder(this)
                    .setTitle(l("استبدال خانة الحفظ؟", "Replace this save slot?"))
                    .setMessage(l("سيُستبدل الحفظ الموجود. تأكد أن الملف من نسخة متوافقة قبل الاستعادة.", "The current save will be replaced. Make sure the file is from a compatible build before restoring it."))
                    .setNegativeButton(l("إلغاء", "Cancel"), null)
                    .setPositiveButton(l("استبدال", "Replace"), (dialog, which) -> copySaveImport(uri, targetSlot))
                    .show();
            return;
        }
        copySaveImport(uri, targetSlot);
    }

    private void copySaveImport(Uri uri, int targetSlot) {
        Thread thread = new Thread(() -> {
            File temporary = null;
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    throw new IOException("Could not open selected save file");
                }
                temporary = new File(getCacheDir(), "slot-import-" + targetSlot + "-" + System.nanoTime() + ".tmp");
                long copied = 0L;
                try (FileOutputStream output = new FileOutputStream(temporary, false)) {
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new IOException("Save import cancelled");
                        }
                        output.write(buffer, 0, count);
                        copied += count;
                        if (copied > MAX_SAVE_SIZE) {
                            throw new IOException("Selected save file is too large");
                        }
                    }
                    output.flush();
                }
                if (copied == 0L) {
                    throw new IOException("Selected save file is empty");
                }
                if (this.destroyed) {
                    temporary.delete();
                    return;
                }
                File staged = temporary;
                this.jobs.add(() -> installImportedSave(staged, targetSlot));
            } catch (Exception error) {
                if (temporary != null) {
                    temporary.delete();
                }
                Log.e("Arena", "Save import failed", error);
                toast(l("ما قدرنا نستورد ملف الحفظ", "Could not import the save file"));
            } finally {
                this.saveTransfer = null;
            }
        }, "arena-save-import");
        startSaveTransfer(thread);
    }

    private void installImportedSave(File temporary, int targetSlot) {
        File destination = slotFile(targetSlot);
        boolean success = !this.destroyed && temporary.isFile() && temporary.length() > 0L && replaceFile(temporary, destination);
        if (!success) {
            temporary.delete();
        }
        toast(success
                ? l("تم استيراد الحفظ إلى " + slotName(targetSlot), "Save imported to " + slotName(targetSlot))
                : l("تعذّر استيراد الحفظ؛ بقيت الخانة كما هي", "Could not import the save; the slot was left unchanged"));
        if (success && "saves".equals(this.pageKind)) {
            runOnUiThread(this::saves);
        }
    }

    private void exportSave(Uri uri, int targetSlot) {
        this.jobs.add(() -> {
            if (this.destroyed) {
                return;
            }
            File source = slotFile(targetSlot);
            if (!source.isFile() || source.length() == 0L) {
                toast(l("الخانة المحددة فارغة", "The selected slot is empty"));
                return;
            }
            File snapshot = new File(getCacheDir(), "slot-export-" + targetSlot + "-" + System.nanoTime() + ".tmp");
            try (FileInputStream input = new FileInputStream(source);
                 FileOutputStream output = new FileOutputStream(snapshot, false)) {
                byte[] buffer = new byte[32768];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                output.flush();
            } catch (IOException error) {
                snapshot.delete();
                Log.e("Arena", "Could not snapshot save for export", error);
                toast(l("تعذّر تجهيز نسخة التصدير", "Could not prepare the export copy"));
                return;
            }
            if (this.destroyed) {
                snapshot.delete();
                return;
            }
            Thread thread = new Thread(() -> {
                try (FileInputStream input = new FileInputStream(snapshot);
                     java.io.OutputStream output = getContentResolver().openOutputStream(uri)) {
                    if (output == null) {
                        throw new IOException("Could not open export destination");
                    }
                    byte[] buffer = new byte[32768];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new IOException("Save export cancelled");
                        }
                        output.write(buffer, 0, count);
                    }
                    output.flush();
                    toast(l("تم تصدير " + slotName(targetSlot), "Exported " + slotName(targetSlot)));
                } catch (Exception error) {
                    Log.e("Arena", "Save export failed", error);
                    toast(l("ما قدرنا نصدر ملف الحفظ", "Could not export the save file"));
                } finally {
                    snapshot.delete();
                    this.saveTransfer = null;
                }
            }, "arena-save-export");
            if (!startSaveTransfer(thread)) {
                snapshot.delete();
            }
        });
    }

    private void importRom(Uri uri) {
        if (this.importingRom || this.destroyed) {
            return;
        }
        this.importingRom = true;
        this.startupError = null;
        this.startupDiagnostic = null;
        home();
        Thread thread = new Thread(() -> {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                if (input == null) {
                    throw new IOException("Could not open selected file");
                }
                installRom(input);
                runOnUiThread(() -> {
                    this.importingRom = false;
                    this.romMissing = false;
                    this.startupError = null;
                    if (!this.destroyed) {
                        home();
                        startWorker();
                    }
                });
            } catch (Exception error) {
                Log.e("Arena", "ROM import failed", error);
                runOnUiThread(() -> {
                    this.importingRom = false;
                    this.romMissing = true;
                    this.startupError = l("ما قدرنا نقرأ ملف اللعبة: ", "Could not read the game file: ") + error.getMessage();
                    if (!this.destroyed) {
                        home();
                    }
                });
            }
        }, "arena-rom-import");
        this.importer = thread;
        thread.start();
    }

    private File installRom(InputStream input) throws IOException {
        File destination = new File(getFilesDir(), "classic5125.md");
        File temporary = new File(getFilesDir(), "classic5125.md.tmp");
        long copied = 0;
        try (FileOutputStream output = new FileOutputStream(temporary, false)) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new IOException("ROM import cancelled");
                }
                copied += count;
                if (copied > ROM_SIZE) {
                    throw new IOException("ROM has an unexpected size");
                }
                output.write(buffer, 0, count);
            }
            output.flush();
            output.getFD().sync();
        } catch (IOException error) {
            temporary.delete();
            throw error;
        }
        if (copied != ROM_SIZE) {
            temporary.delete();
            throw new IOException("ROM has an unexpected size");
        }
        if (!replaceFile(temporary, destination)) {
            temporary.delete();
            throw new IOException("Could not move the validated ROM into app storage");
        }
        return destination;
    }

    private boolean replaceFile(File source, File destination) {
        if (source.renameTo(destination)) {
            return true;
        }
        File backup = new File(destination.getParentFile(), destination.getName() + ".bak");
        if (backup.exists() && !backup.delete()) {
            return false;
        }
        boolean hadDestination = destination.exists();
        if (hadDestination && !destination.renameTo(backup)) {
            return false;
        }
        if (source.renameTo(destination)) {
            if (hadDestination) {
                backup.delete();
            }
            return true;
        }
        if (hadDestination && !backup.renameTo(destination)) {
            Log.e("Arena", "Could not restore the previous file after a failed replacement");
        }
        return false;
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

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        boolean gamepad = event.isFromSource(android.view.InputDevice.SOURCE_GAMEPAD)
                || event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)
                || event.isFromSource(android.view.InputDevice.SOURCE_DPAD);
        if (!gamepad) {
            return super.dispatchKeyEvent(event);
        }
        int keyCode = event.getKeyCode();
        if (this.captureReleasePending && event.getDeviceId() == this.captureReleaseDevice && keyCode == this.captureReleaseKey && event.getAction() == KeyEvent.ACTION_UP) {
            this.captureReleasePending = false;
            return true;
        }
        if (this.captureGamepadAction >= 0 && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                toast(l("زر القائمة محجوز للتنقل", "The Mode button is reserved for menu navigation"));
                return true;
            }
            int action = this.captureGamepadAction;
            String[] actionNames = gamepadActionNames();
            for (int i = 0; i < GAMEPAD_PREF_KEYS.length; i++) {
                if (i != action && this.pref.getInt(GAMEPAD_PREF_KEYS[i], GAMEPAD_DEFAULT_CODES[i]) == keyCode) {
                    String existing = actionNames[i];
                    toast(l("الزر مخصص مسبقاً لـ " + existing, "That button is already assigned to " + existing));
                    return true;
                }
            }
            this.pref.edit().putInt(GAMEPAD_PREF_KEYS[action], keyCode).apply();
            this.captureGamepadAction = -1;
            this.captureReleasePending = true;
            this.captureReleaseDevice = event.getDeviceId();
            this.captureReleaseKey = keyCode;
            this.hardwareKeys.clear();
            updateCombinedMask();
            String name = actionNames[action];
            toast(l("تم تخصيص " + name, name + " was remapped"));
            return true;
        }
        if (!this.ready) {
            return super.dispatchKeyEvent(event);
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (this.menu) {
                    play();
                } else {
                    home();
                }
            }
            return true;
        }
        if (this.menu) {
            return super.dispatchKeyEvent(event);
        }
        int bits = gamepadBits(keyCode);
        if (bits == 0) {
            return super.dispatchKeyEvent(event);
        }
        long key = (((long) event.getDeviceId()) << 32) | (keyCode & 0xffffffffL);
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) {
                if ((bits & 64) != 0) {
                    this.hardwareFacing = 64;
                } else if ((bits & 128) != 0) {
                    this.hardwareFacing = 128;
                }
                this.hardwareKeys.put(key, bits);
                updateCombinedMask();
            }
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_UP) {
            this.hardwareKeys.remove(key);
            updateCombinedMask();
            return true;
        }
        return true;
    }

    private int gamepadBits(int keyCode) {
        int bits = 0;
        for (int i = 0; i < GAMEPAD_PREF_KEYS.length; i++) {
            int mappedCode = this.pref.getInt(GAMEPAD_PREF_KEYS[i], GAMEPAD_DEFAULT_CODES[i]);
            if (keyCode == mappedCode) {
                bits |= i == 10 || i == 11 ? 2048 | this.hardwareFacing : GAMEPAD_ACTION_BITS[i];
            }
        }
        return bits;
    }

    private String[] gamepadActionNames() {
        return new String[]{
                l("اتجاه أعلى", "Up"), l("اتجاه أسفل", "Down"), l("اتجاه يسار", "Left"), l("اتجاه يمين", "Right"),
                "A", "B", "C", "X", "Y", "Z", "L1", "R1", l("بدء", "Start")
        };
    }

    private void remapGamepad() {
        String[] names = gamepadActionNames();
        new AlertDialog.Builder(this)
                .setTitle(l("اختر الزر الذي تريد تغييره", "Choose the gamepad action to remap"))
                .setItems(names, (dialog, which) -> {
                    this.captureGamepadAction = which;
                    toast(l("اضغط الزر الجديد على يد التحكم", "Press the new button on your gamepad"));
                })
                .setNegativeButton(l("إلغاء", "Cancel"), null)
                .show();
    }

    private void resetGamepadMappings() {
        SharedPreferences.Editor editor = this.pref.edit();
        for (String key : GAMEPAD_PREF_KEYS) {
            editor.remove(key);
        }
        editor.apply();
        this.captureGamepadAction = -1;
        this.captureReleasePending = false;
        this.hardwareKeys.clear();
        updateCombinedMask();
        toast(l("رجعت أزرار يد التحكم للوضع الافتراضي", "Gamepad mappings reset to default"));
    }

    private void updateCombinedMask() {
        int hardware = 0;
        for (int bits : this.hardwareKeys.values()) {
            hardware |= bits;
        }
        this.hardwareMask = hardware;
        this.mask = this.touchMask | hardware;
        if (this.pad != null) {
            this.pad.invalidate();
        }
    }

    private void clearInput() {
        this.touchMask = 0;
        this.hardwareMask = 0;
        this.hardwareKeys.clear();
        this.mask = 0;
        if (this.pad != null) {
            this.pad.invalidate();
        }
    }

    void toast(String str) {
        if (!this.destroyed) {
            runOnUiThread(() -> {
                if (!this.destroyed) {
                    Toast.makeText(this, str, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    public String localize(String arabic, String english) {
        return l(arabic, english);
    }

    @Override
    public int currentMask() {
        return this.mask;
    }

    @Override
    public boolean finishAvailable() {
        return this.fin;
    }

    @Override
    public boolean finishMoveActive() {
        return this.inMove;
    }

    @Override
    public boolean isEditingLayout() {
        return this.edit;
    }

    @Override
    public void onMaskChanged(int mask) {
        this.touchMask = mask;
        updateCombinedMask();
    }

    @Override
    public void onQuickSave() {
        quick(true);
    }

    @Override
    public void onQuickLoad() {
        quick(false);
    }

    @Override
    public void onOpenMenu() {
        home();
    }

    @Override
    public void onFinishButton() {
        finishes();
    }

    @Override
    public void onSaveLayout() {
        saveLayout();
    }

    @Override
    public boolean isPaused() {
        return this.paused;
    }

    @Override
    public boolean isMenuOpen() {
        return this.menu;
    }

    @Override
    public boolean isMuted() {
        return this.mute;
    }

    @Override
    public boolean isEditingControls() {
        return this.edit;
    }

    @Override
    public boolean isQuitting() {
        return this.quit;
    }

    @Override
    public float volume() {
        return this.volume;
    }

    private File prepareRom() throws IOException {
        File destination = new File(getFilesDir(), "classic5125.md");
        if (destination.isFile() && destination.length() == ROM_SIZE) {
            return destination;
        }
        for (String asset : getAssets().list("")) {
            if ("game.bin".equals(asset)) {
                try (InputStream input = getAssets().open("game.bin")) {
                    return installRom(input);
                }
            }
        }
        return null;
    }

    private void reportRomMissing() {
        runOnUiThread(() -> {
            this.romMissing = true;
            this.startupError = null;
            this.startupDiagnostic = null;
            if (!this.destroyed) {
                home();
            }
        });
    }

    private void reportStartupFailure(Throwable error) {
        Log.e("Arena", "Emulator startup failed", error);
        if (this.destroyed) {
            return;
        }
        runOnUiThread(() -> {
            if (this.destroyed) {
                return;
            }
            this.startupError = l("تعذّر تشغيل المحاكي. راجع ملف اللعبة ومكتبات الجهاز.", "The emulator could not start. Check the game file and device libraries.");
            StringBuilder details = new StringBuilder();
            Throwable cause = error;
            int depth = 0;
            while (cause != null && depth < 5) {
                if (depth > 0) {
                    details.append("\nCaused by: ");
                }
                details.append(cause.getClass().getName());
                if (cause.getMessage() != null) {
                    details.append(": ").append(cause.getMessage());
                }
                cause = cause.getCause();
                depth++;
            }
            this.startupDiagnostic = details
                    + "\nAndroid API: " + Build.VERSION.SDK_INT
                    + "\nDevice: " + Build.MANUFACTURER + " " + Build.MODEL
                    + "\nSupported ABIs: " + Arrays.toString(Build.SUPPORTED_ABIS);
            this.romMissing = false;
            this.started = false;
            home();
        });
    }

    private void copyStartupDiagnostics() {
        String details = this.startupDiagnostic;
        if (details == null || details.trim().isEmpty()) {
            details = l("ما في تفاصيل خطأ متاحة حالياً.", "No startup diagnostics are available yet.");
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Arena startup diagnostics", details));
            toast(l("تم نسخ تفاصيل التشغيل", "Startup diagnostics copied"));
        } else {
            toast(l("تعذّر الوصول إلى الحافظة", "Could not access the clipboard"));
        }
    }

    void loop() {
        AudioOutput audioOutput = null;
        boolean coreStarted = false;
        try {
            if (nativeLoadFailure != null) {
                throw new IOException("Native libraries could not be loaded", nativeLoadFailure);
            }
            File rom = prepareRom();
            if (rom == null) {
                reportRomMissing();
                return;
            }
            if (rom.length() != ROM_SIZE) {
                throw new IOException("ROM has an unexpected size");
            }
            int sampleRate = init(rom.getAbsolutePath());
            if (sampleRate <= 0) {
                throw new IOException("Native core rejected the selected ROM");
            }
            coreStarted = true;
            if (this.destroyed || this.quit) {
                return;
            }
            audioOutput = new AudioOutput(sampleRate, this);
            audioOutput.start();
            short[] samples = new short[8192];
            this.ready = true;
            runOnUiThread(this::refreshHomeIfShowing);
            long nextFrame = 0;
            int finishCountdown = 0;
            while (!this.quit) {
                if (this.paused) {
                    Thread.sleep(40L);
                    nextFrame = 0;
                    continue;
                }
                Runnable job;
                while ((job = this.jobs.poll()) != null) {
                    job.run();
                    nextFrame = 0;
                    finishCountdown = 0;
                }
                if (this.menu || this.edit) {
                    Thread.sleep(12L);
                    nextFrame = 0;
                    continue;
                }
                int currentAction = this.action;
                this.action = -1;
                int result = step(this.mask, this.flags, currentAction, samples);
                if ((result & 131072) != 0) {
                    finishCountdown = 105;
                } else if (finishCountdown > 0) {
                    finishCountdown--;
                }
                boolean showFinish = (result & 65536) != 0 || finishCountdown > 0;
                boolean inFinishMove = finishCountdown > 0;
                if (this.fin != showFinish || this.inMove != inFinishMove) {
                    this.fin = showFinish;
                    this.inMove = inFinishMove;
                    this.pad.postInvalidateOnAnimation();
                }
                int audioLength = result & 65535;
                audioOutput.send(samples, audioLength);
                long now = System.nanoTime();
                if (nextFrame == 0 || now - nextFrame > 80_000_000L) {
                    nextFrame = now;
                }
                if (now - nextFrame < 18_000_000L) {
                    this.screen.send();
                }
                nextFrame += audioLength > 0 ? (((long) audioLength) * 500_000_000L) / sampleRate : 16_700_000L;
                long delay = nextFrame - System.nanoTime();
                if (delay > 0) {
                    LockSupport.parkNanos(delay);
                }
            }
        } catch (InterruptedException error) {
            if (!this.quit) {
                Thread.currentThread().interrupt();
                reportStartupFailure(error);
            }
        } catch (Exception | LinkageError error) {
            if (!this.quit) {
                reportStartupFailure(error);
            }
        } finally {
            this.ready = false;
            if (audioOutput != null) {
                audioOutput.requestStop();
                try {
                    audioOutput.join(300L);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            }
            if (coreStarted) {
                try {
                    closeCore();
                } catch (RuntimeException | LinkageError error) {
                    Log.e("Arena", "Could not close native core", error);
                }
            }
        }
    }

    private void refreshHomeIfShowing() {
        if (!this.destroyed && !isFinishing() && this.atHome) {
            home();
        }
    }

    void play() {
        if (this.ready) {
            clearInput();
            this.atHome = false;
            this.started = true;
            View view = this.panel;
            if (view != null) {
                this.root.removeView(view);
            }
            this.panel = null;
            this.pad.setVisibility(0);
            this.menu = false;
            this.pageKind = "game";
            immersive();
        }
    }

    void launch(int i) {
        if (this.ready) {
            this.jobs.add(() -> m16lambda$3$iqalawitrilogyArena(i));
            play();
        }
    }

    void quick(boolean z) {
        if (this.ready) {
            File temporary = new File(getFilesDir(), "classic-slot" + this.slot + ".tmp");
            File slotFile = new File(getFilesDir(), "classic-slot" + this.slot);
            this.jobs.add(() -> processState(z, temporary, slotFile));
        }
    }

    private void processState(boolean save, File temporary, File slotFile) {
        String str;
        String str2;
        if (save) {
            temporary.delete();
        }
        boolean success = state((save ? temporary : slotFile).getPath(), save);
        if (save && success) {
            success = replaceFile(temporary, slotFile);
            if (!success) {
                temporary.delete();
            }
        }
        if (!success) {
            str = "تعذّرت العملية، تحقق من خانة الحفظ";
            str2 = "Check save slot";
        } else if (save) {
            str = "تم الحفظ";
            str2 = "Saved";
        } else {
            str = "تمت الاستعادة";
            str2 = "Restored";
        }
        toast(l(str, str2));
        if (success && save && "saves".equals(this.pageKind)) {
            runOnUiThread(this::saves);
        }
        if (!success || save) {
            return;
        }
        runOnUiThread(this::play);
    }

    void page(String str) {
        this.menu = true;
        this.pageKind = "other";
        clearInput();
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
        imageView.setImageResource(R.drawable.menu_art);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        linearLayout.addView(imageView, new LinearLayout.LayoutParams(0, -1, 0.36f));
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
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
        textView.setContentDescription(str);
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
        button.setContentDescription(str);
        button.setMinHeight(dp(48));
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{-9954536, -13497589});
        gradientDrawable.setStroke(dp(1), -4950215);
        gradientDrawable.setCornerRadius(dp(7));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(1728034867), gradientDrawable, null));
        button.setOnClickListener(view -> runnable.run());
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dp(5);
        this.list.addView(button, layoutParams);
    }

    void back() {
        btn(l("القائمة الرئيسية", "Main menu"), this::home);
    }

    void home() {
        page("ULTIMATE MORTAL KOMBAT\nTRILOGY   •   2026");
        this.atHome = true;
        note(l("إعداد و تطوير المهندس عصام العلوي", "Prepared and developed by Eng. Issam Al Alawi"));
        note(l("تطوير وصيانة تعديلات أندرويد: محمد جمال نعمه", "Android modifications maintained by محمد جمال نعمه"));
        if (this.started) {
            btn(l("متابعة القتال", "Resume"), this::play);
        }
        if (this.ready) {
            btn(l("بدء اللعبة", "Start game"), this::launchDefault);
            btn(l("الأسرار والمقاطع والموسيقى", "Secrets, scenes & music"), this::extras);
            btn(l("دليل حركات المقاتلين", "Fighter move guide"), this::moveGuide);
            btn(l("الغش والفنش التلقائي", "Cheats & auto finish"), this::cheats);
            btn(l("الصوت والتحكم", "Audio & controls"), this::settings);
            btn(l("الحفظ والاستعادة", "Save & restore"), this::saves);
        } else if (this.importingRom) {
            note(l("جارٍ نسخ ملف اللعبة إلى ذاكرة التطبيق…", "Copying game file into app storage…"));
        } else if (this.romMissing) {
            note(l("اختَر ملف لعبة تملكه حتى يبدأ المحاكي.", "Select a game file you own to start the emulator."));
            btn(l("اختيار ملف اللعبة", "Choose game file"), this::chooseRom);
        } else {
            note(this.startupError == null ? l("جارٍ تجهيز المحاكي…", "Starting emulator…") : this.startupError);
            if (this.startupError != null) {
                btn(l("نسخ تفاصيل الخطأ", "Copy diagnostics"), this::copyStartupDiagnostics);
                if (nativeLoadFailure == null) {
                    btn(l("اختيار ملف لعبة آخر", "Choose another game file"), this::chooseRom);
                }
            }
        }
        btn(this.ar ? "English" : "العربية", this::toggleLanguage);
        btn(l("الإهداء وفريق التطوير", "Dedication & credits"), this::credits);
        btn(l("خروج", "Exit"), this::finish);
    }

    private void launchDefault() {
        launch(0);
    }

    private void toggleLanguage() {
        this.ar = !this.ar;
        this.pref.edit().putBoolean("ar", this.ar).apply();
        this.pad.refreshAccessibilityDescription();
        home();
    }

    void extras() {
        page(l("خزنة الأسرار", "The vault"));
        note(l("هذه الاختصارات تعيد تشغيل اللعبة. احفظ مباراتك أولاً.", "These shortcuts restart the game. Save your match first."));
        btn(l("القائمة المفتوحة • الأسرار والأكواد", "Unlocked main menu"), () -> launch(-1));
        btn(l("اختبار الصوت والموسيقى", "Sound test & music"), () -> launch(2));
        note(l("غيّر الرقم بالأسهم، واضغط A للتشغيل أو B لاستئناف الموسيقى. تشمل القائمة المؤثرات.", "Choose a number with the arrows. A plays sound, B resumes music. Includes effects."));
        btn(l("المقدمة السينمائية", "Opening sequence"), () -> launch(-2));
        btn(l("خيارات اللعبة وعرض الأكواد", "Options & code demo"), () -> launch(1));
        btn(l("الأسرار • الوقت وشاشة الفوز", "Secrets • timer & win screen"), () -> launch(3));
        btn(l("أكواد الإنهاء والجوائز", "Killer codes & prizes"), () -> launch(4));
        back();
    }

    private LinkedHashMap<String, String> readMoveSections() throws IOException {
        LinkedHashMap<String, String> sections = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open("moves"), StandardCharsets.UTF_8))) {
            String currentFighter = null;
            StringBuilder section = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.matches("[A-Z0-9][A-Z0-9 _-]*:") && !trimmed.startsWith("SPECIAL MOVES")) {
                    if (currentFighter != null) {
                        sections.put(currentFighter, section.toString().trim());
                    }
                    currentFighter = trimmed.substring(0, trimmed.length() - 1).trim();
                    section.setLength(0);
                } else if (currentFighter != null) {
                    section.append(line).append('\n');
                }
            }
            if (currentFighter != null) {
                sections.put(currentFighter, section.toString().trim());
            }
        }
        return sections;
    }

    private void moveGuide() {
        page(l("دليل حركات المقاتلين", "Fighter move guide"));
        LinkedHashMap<String, String> sections;
        try {
            sections = readMoveSections();
        } catch (IOException error) {
            note(l("ملف الحركات غير متوفر.", "The moves file is not available."));
            back();
            return;
        }
        if (sections.isEmpty()) {
            note(l("ما لقينا حركات داخل الملف.", "No fighter moves were found in the file."));
            back();
            return;
        }
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint(l("ابحث عن مقاتل", "Search fighters"));
        search.setContentDescription(l("بحث عن مقاتل", "Search for a fighter"));
        this.list.addView(search, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        this.list.addView(results, new LinearLayout.LayoutParams(-1, -2));
        renderMoveResults(results, sections, "");
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                renderMoveResults(results, sections, text.toString());
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });
        back();
    }

    private void renderMoveResults(LinearLayout results, Map<String, String> sections, String query) {
        results.removeAllViews();
        String filter = query.trim().toLowerCase(Locale.ROOT);
        int matches = 0;
        for (Map.Entry<String, String> entry : sections.entrySet()) {
            if (!entry.getKey().toLowerCase(Locale.ROOT).contains(filter)) {
                continue;
            }
            matches++;
            Button fighter = new Button(this);
            fighter.setAllCaps(false);
            fighter.setText(entry.getKey());
            fighter.setMinHeight(dp(46));
            fighter.setOnClickListener(view -> showMoveSection(entry.getKey(), entry.getValue()));
            results.addView(fighter, new LinearLayout.LayoutParams(-1, -2));
        }
        if (matches == 0) {
            TextView empty = new TextView(this);
            empty.setGravity(17);
            empty.setPadding(dp(8), dp(16), dp(8), dp(16));
            empty.setText(l("ما لقينا مقاتل بهالاسم.", "No fighter matches that name."));
            results.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void showMoveSection(String fighter, String moves) {
        page(fighter);
        TextView content = new TextView(this);
        content.setText(moves);
        content.setTextColor(-1);
        content.setTextSize(16.0f);
        content.setPadding(dp(12), dp(10), dp(12), dp(14));
        content.setTextIsSelectable(true);
        this.list.addView(content, new LinearLayout.LayoutParams(-1, -2));
        back();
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
            btn(String.valueOf((this.flags & i2) > 0 ? "◆  " : "◇  ") + strArr[i], () -> toggleCheat(i2));
        }
        back();
    }

    private void toggleCheat(int i) {
        this.flags = i ^ this.flags;
        this.pref.edit().putInt("flags", this.flags).apply();
        cheats();
    }

    private void selectSlot(int i) {
        this.slot = i;
        this.pref.edit().putInt("slot", i).apply();
        saves();
    }

    void saves() {
        page(l("خانات الحفظ", "Save slots"));
        this.pageKind = "saves";
        note(l("استورد ملف حفظ من نسخة متوافقة؛ الاستعادة تستخدم تنسيق المحاكي كما هو.", "Import a save from a compatible build; restore uses the emulator's existing state format."));
        int i = 0;
        while (i < 3) {
            String detail = "";
            int i2 = i + 1;
            StringBuilder sbAppend = new StringBuilder(String.valueOf(this.slot == i ? "◆ " : "")).append(slotName(i));
            File save = slotFile(i);
            if (save.isFile()) {
                Locale locale = this.ar ? new Locale("ar") : Locale.US;
                String time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(new Date(save.lastModified()));
                detail = "  • " + time;
            } else {
                detail = "  • " + l("فارغة", "Empty");
            }
            int selectedSlot = i;
            btn(sbAppend.append(detail).toString(), () -> selectSlot(selectedSlot));
            i = i2;
        }
        if (this.started) {
            btn(l("حفظ الآن", "Save now"), () -> quick(true));
        }
        btn(l("استعادة", "Restore"), () -> quick(false));
        btn(l("إعادة تسمية الخانة المحددة", "Rename selected slot"), this::renameSelectedSlot);
        btn(l("استيراد ملف إلى الخانة المحددة", "Import file into selected slot"), this::requestSaveImport);
        btn(l("تصدير الخانة المحددة", "Export selected slot"), this::requestSaveExport);
        back();
    }

    private void toggleMute() {
        this.mute = !this.mute;
        this.pref.edit().putBoolean("mute", this.mute).apply();
        settings();
    }

    void settings() {
        String str;
        String str2;
        page(l("الصوت والتحكم", "Audio & controls"));
        note(l("↑✦ لكمة صاعدة • ↶ ركلة خلفية بحسب آخر اتجاه • يظهر الفنش عند الفوز", "↑✦ Uppercut • ↶ Back kick using last direction • Finish appears on victory"));
        note(l("تقدر توصل يد تحكم USB أو Bluetooth.", "USB and Bluetooth gamepads are supported."));
        if (this.mute) {
            str = "الصوت متوقف";
            str2 = "Sound off";
        } else {
            str = "الصوت يعمل";
            str2 = "Sound on";
        }
        btn(l(str, str2), this::toggleMute);
        btn(l("مستوى الصوت: ", "Volume: ") + Math.round(this.volume * 100.0f) + "%", this::cycleVolume);
        btn(l("تصغير أزرار التحكم", "Smaller controls"), () -> adjustButtonScale(-0.1f));
        btn(l("تكبير أزرار التحكم", "Larger controls"), () -> adjustButtonScale(0.1f));
        btn(l("شفافية الأزرار: ", "Button opacity: ") + Math.round(this.pad.opacity() * 100.0f) + "%", this::cycleButtonOpacity);
        btn(l("أزرار كبيرة وواضحة", "Large, high-contrast controls"), this::highContrastControls);
        btn(l("تغيير أماكن الأزرار", "Move controls"), this::editControls);
        btn(l("إعادة توزيع الأزرار الافتراضي", "Reset layout"), this::resetControls);
        btn(l("تخصيص أزرار يد التحكم", "Remap gamepad buttons"), this::remapGamepad);
        btn(l("استعادة أزرار يد التحكم الافتراضية", "Reset gamepad buttons"), this::resetGamepadMappings);
        back();
    }

    private void cycleVolume() {
        float next = this.volume >= 0.99f ? 0.0f : Math.min(1.0f, this.volume + 0.2f);
        this.volume = next;
        this.pref.edit().putFloat("volume", next).apply();
        settings();
    }

    private void adjustButtonScale(float delta) {
        float next = Math.max(0.65f, Math.min(1.75f, this.pad.scale() + delta));
        this.pad.setScale(next);
        this.pref.edit().putFloat("buttonScale", next).apply();
        settings();
    }

    private void highContrastControls() {
        this.pad.setScale(1.5f);
        this.pad.setOpacity(1.0f);
        this.pref.edit().putFloat("buttonScale", 1.5f).putFloat("buttonOpacity", 1.0f).apply();
        settings();
    }

    private void cycleButtonOpacity() {
        float[] values = {0.3f, 0.5f, 0.65f, 0.82f, 1.0f};
        int next = 0;
        for (int i = 0; i < values.length; i++) {
            if (this.pad.opacity() < values[i] - 0.01f) {
                next = i;
                break;
            }
            next = (i + 1) % values.length;
        }
        this.pad.setOpacity(values[next]);
        this.pref.edit().putFloat("buttonOpacity", values[next]).apply();
        settings();
    }

    private void editControls() {
        this.edit = true;
        play();
        this.pad.invalidate();
    }

    private void resetControls() {
        this.pad.reset();
        saveLayout();
    }

    void saveLayout() {
        this.edit = false;
        SharedPreferences.Editor editorEdit = this.pref.edit();
        this.pad.writeLayout(editorEdit);
        editorEdit.apply();
        settings();
    }

    void credits() {
        page(l("إهداء", "Dedication"));
        note(l("إعداد و تطوير المهندس عصام العلوي\n\nإلى كل من تقاسم مع صديق ذراع التحكّم، وحفظ حركات مقاتله المفضّل عن ظهر قلب. هذه التجربة هدية لجميع محبّي السلسلة الكلاسيكية، لتعود تلك الجولات من جديد.", "Android edition by Eng. Issam Al Alawi\nFor everyone who shared a controller with a friend and learned a favorite fighter’s moves by heart. This edition is dedicated to all fans of the classic series."));
        note(l("تطوير وصيانة تعديلات أندرويد: محمد جمال نعمه", "Android modifications maintained by محمد جمال نعمه"));
        note("UMKT h23 • KABAL_MK\nGenesis Plus GX • Eke-Eke / Charles MacDonald");
        back();
        try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(getAssets().open("LICENSE.txt"), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                sb.append(line).append("\n");
            }
            label(sb.toString(), 12, -3355444);
        } catch (IOException error) {
            note(l("تعذّرت قراءة ملف الترخيص.", "Could not read the license file."));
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
            int selectedFinish = i;
            btn(strArr[i], () -> selectFinish(selectedFinish));
        }
        btn(l("عودة", "Back"), this::play);
    }

    private void selectFinish(int i) {
        this.action = i;
        play();
    }

}
