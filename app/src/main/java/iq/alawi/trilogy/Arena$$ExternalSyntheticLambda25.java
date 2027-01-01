package iq.alawi.trilogy;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class Arena$$ExternalSyntheticLambda25 implements Runnable {
    public final /* synthetic */ Arena f$0;

    public /* synthetic */ Arena$$ExternalSyntheticLambda25(Arena arena) {
        this.f$0 = arena;
    }

    @Override // java.lang.Runnable
    public final void run() {
        try {
            this.f$0.loop();
        } catch (Throwable throwable) {
            android.util.Log.e("Arena", "loop", throwable);
        }
    }
}
