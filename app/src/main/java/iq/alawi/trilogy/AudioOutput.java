package iq.alawi.trilogy;

import android.media.AudioTrack;
import android.os.Process;
import android.util.Log;

import java.io.IOException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Owns the PCM queue and the AudioTrack used by the native core. */
final class AudioOutput extends Thread {
    interface State {
        boolean isPaused();

        boolean isMenuOpen();

        boolean isMuted();

        boolean isEditingControls();

        boolean isQuitting();

        float volume();
    }

    private static final int BLOCK_SAMPLES = 8192;
    private final ArrayBlockingQueue<Block> free = new ArrayBlockingQueue<>(6);
    private final ArrayBlockingQueue<Block> queue = new ArrayBlockingQueue<>(5);
    private final State state;
    private final int rate;
    private volatile float volume;
    private volatile boolean stopping;

    AudioOutput(int rate, State state) {
        super("arena-audio");
        this.rate = rate;
        this.state = state;
        this.volume = clamp(state.volume());
        for (int i = 0; i < 6; i++) {
            this.free.offer(new Block());
        }
    }

    void setVolume(float volume) {
        this.volume = clamp(volume);
    }

    private static float clamp(float volume) {
        return Math.max(0.0f, Math.min(1.0f, volume));
    }

    void send(short[] samples, int length) {
        if (length <= 0 || this.state.isMuted() || this.state.isQuitting() || this.stopping) {
            return;
        }
        Block block = this.free.poll();
        if (block == null) {
            return;
        }
        block.length = Math.min(length, Math.min(samples.length, block.data.length));
        System.arraycopy(samples, 0, block.data, 0, block.length);
        if (!this.queue.offer(block)) {
            this.free.offer(block);
        }
    }

    void requestStop() {
        this.stopping = true;
        interrupt();
    }

    private AudioTrack createTrack() throws IOException {
        int minimum = AudioTrack.getMinBufferSize(this.rate, 12, 2);
        AudioTrack track = new AudioTrack(3, this.rate, 12, 2, Math.max(8192, minimum), 1);
        if (track.getState() != AudioTrack.STATE_INITIALIZED) {
            track.release();
            throw new IOException("AudioTrack could not initialize");
        }
        track.setVolume(this.volume);
        return track;
    }

    private void pauseTrack(AudioTrack track) {
        if (track != null) {
            try {
                if (track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                    return;
                }
                track.pause();
                track.flush();
            } catch (RuntimeException error) {
                Log.w("Arena", "Could not pause audio track", error);
            }
        }
    }

    private void releaseTrack(AudioTrack track) {
        if (track != null) {
            try {
                track.release();
            } catch (RuntimeException error) {
                Log.w("Arena", "Could not release audio track", error);
            }
        }
    }

    @Override
    public void run() {
        AudioTrack track = null;
        try {
            try {
                Process.setThreadPriority(-16);
            } catch (SecurityException error) {
                Log.w("Arena", "Could not raise audio thread priority", error);
            }
            while (!this.stopping && !this.state.isQuitting()) {
                Block block;
                try {
                    block = this.queue.poll(80L, TimeUnit.MILLISECONDS);
                } catch (InterruptedException error) {
                    if (this.stopping || this.state.isQuitting()) {
                        break;
                    }
                    continue;
                }
                if (block == null) {
                    pauseTrack(track);
                    continue;
                }
                try {
                    if (this.state.isPaused() || this.state.isMenuOpen() || this.state.isMuted() || this.state.isEditingControls()) {
                        pauseTrack(track);
                        continue;
                    }
                    if (track == null) {
                        track = createTrack();
                    }
                    track.setVolume(this.volume);
                    if (track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
                        track.play();
                    }
                    int offset = 0;
                    while (offset < block.length && !this.stopping && !this.state.isQuitting() && !this.state.isPaused()) {
                        int written = track.write(block.data, offset, block.length - offset);
                        if (written <= 0) {
                            throw new IOException("AudioTrack write failed: " + written);
                        }
                        offset += written;
                    }
                } catch (Exception error) {
                    Log.e("Arena", "Audio playback failed", error);
                    releaseTrack(track);
                    track = null;
                } finally {
                    this.free.offer(block);
                }
            }
        } finally {
            releaseTrack(track);
            Block queued;
            while ((queued = this.queue.poll()) != null) {
                this.free.offer(queued);
            }
        }
    }

    private static final class Block {
        final short[] data = new short[BLOCK_SAMPLES];
        int length;
    }
}
