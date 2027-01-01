package iq.alawi.trilogy;

import java.io.File;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class Arena$$ExternalSyntheticLambda1 implements Runnable {
    public final /* synthetic */ Arena f$0;
    public final /* synthetic */ boolean f$1;
    public final /* synthetic */ File f$2;
    public final /* synthetic */ File f$3;

    public /* synthetic */ Arena$$ExternalSyntheticLambda1(Arena arena, boolean z, File file, File file2) {
        this.f$0 = arena;
        this.f$1 = z;
        this.f$2 = file;
        this.f$3 = file2;
    }

    @Override // java.lang.Runnable
    public final void run() {
        this.f$0.m18lambda$4$iqalawitrilogyArena(this.f$1, this.f$2, this.f$3);
    }
}
