package dev.svcquickcall.client;

import dev.svcquickcall.QuickCallMod;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Plays the incoming-call ringtone (looping) on its own audio line, independent of
 * Minecraft's OGG-only sound engine, so that players can use any MP3 file as ringtone.
 */
public final class RingtonePlayer {
    private static final String DEFAULT_RESOURCE = "/assets/svc-quickcall/ringtone.mp3";
    private static final long MAX_RING_MILLIS = 45_000L;

    private static final Object LOCK = new Object();
    private static Thread thread;
    private static AtomicBoolean stopFlag = new AtomicBoolean(true);

    private RingtonePlayer() {}

    /** Location where the player's own ringtone is stored once chosen. */
    public static Path customFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("svc-quickcall-ringtone.mp3");
    }

    public static boolean hasCustom() {
        return Files.isRegularFile(customFile());
    }

    /** Validates and installs an MP3 chosen by the player. Returns null on success, otherwise an error text. */
    public static String installCustom(Path source) {
        try {
            if (!Files.isRegularFile(source)) return "File not found";
            Pcm pcm = decode(Files.newInputStream(source));
            if (pcm == null || pcm.data.length == 0) return "Not a valid MP3 file";
            Files.createDirectories(customFile().getParent());
            Files.copy(source, customFile(), StandardCopyOption.REPLACE_EXISTING);
            return null;
        } catch (Exception e) {
            QuickCallMod.LOGGER.warn("Could not use ringtone {}", source, e);
            return "Could not read file";
        }
    }

    public static void resetToDefault() {
        stop();
        try {
            Files.deleteIfExists(customFile());
        } catch (IOException e) {
            QuickCallMod.LOGGER.warn("Could not delete custom ringtone", e);
        }
    }

    public static boolean isPlaying() {
        synchronized (LOCK) {
            return thread != null && thread.isAlive();
        }
    }

    /** Starts the looping ringtone (client thread). Restarts if already playing. */
    public static void start() {
        start(MAX_RING_MILLIS);
    }

    public static void start(long maxMillis) {
        stop();
        float volume = 1.0f;
        try {
            volume = MinecraftClient.getInstance().options.getSoundVolume(SoundCategory.MASTER);
        } catch (Throwable ignored) { }
        final float vol = volume;
        if (vol <= 0.0f) return;
        synchronized (LOCK) {
            AtomicBoolean flag = new AtomicBoolean(false);
            stopFlag = flag;
            Thread t = new Thread(() -> run(flag, vol, maxMillis), "SVC-QuickCall-Ringtone");
            t.setDaemon(true);
            thread = t;
            t.start();
        }
    }

    public static void stop() {
        Thread t;
        synchronized (LOCK) {
            stopFlag.set(true);
            t = thread;
            thread = null;
        }
        if (t != null && t != Thread.currentThread()) t.interrupt();
    }

    private static void run(AtomicBoolean stopRequested, float volume, long maxMillis) {
        SourceDataLine line = null;
        try {
            Pcm pcm = loadCurrent();
            if (pcm == null && hasCustom()) pcm = decodeDefault();
            if (pcm == null || pcm.data.length == 0) return;

            AudioFormat format = new AudioFormat(pcm.sampleRate, 16, pcm.channels, true, false);
            line = AudioSystem.getSourceDataLine(format);
            line.open(format);
            applyVolume(line, volume);
            line.start();

            long deadline = System.currentTimeMillis() + maxMillis;
            int chunk = Math.max(2, (pcm.channels * 2) * 2048);
            while (!stopRequested.get() && System.currentTimeMillis() < deadline) {
                for (int off = 0; off < pcm.data.length && !stopRequested.get(); off += chunk) {
                    int len = Math.min(chunk, pcm.data.length - off);
                    len -= len % (pcm.channels * 2);
                    if (len <= 0) break;
                    line.write(pcm.data, off, len);
                    if (System.currentTimeMillis() >= deadline) break;
                }
            }
            if (!stopRequested.get()) line.drain();
        } catch (Throwable e) {
            if (!stopRequested.get()) QuickCallMod.LOGGER.warn("Ringtone playback failed", e);
        } finally {
            if (line != null) {
                try { line.stop(); line.flush(); line.close(); } catch (Throwable ignored) { }
            }
        }
    }

    private static void applyVolume(SourceDataLine line, float volume) {
        try {
            if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
                float db = (float) (20.0 * Math.log10(Math.max(volume, 0.0001f)));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
        } catch (Throwable ignored) { }
    }

    private static Pcm loadCurrent() {
        if (hasCustom()) {
            try (InputStream in = Files.newInputStream(customFile())) {
                return decode(in);
            } catch (Exception e) {
                QuickCallMod.LOGGER.warn("Custom ringtone unusable, falling back to default", e);
            }
        }
        return decodeDefault();
    }

    private static Pcm decodeDefault() {
        try (InputStream in = RingtonePlayer.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (in == null) {
                QuickCallMod.LOGGER.warn("Default ringtone resource missing");
                return null;
            }
            return decode(in);
        } catch (Exception e) {
            QuickCallMod.LOGGER.warn("Default ringtone could not be decoded", e);
            return null;
        }
    }

    private static Pcm decode(InputStream raw) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int rate = 44100;
        int channels = 2;
        Bitstream bitstream = new Bitstream(raw);
        try {
            Decoder decoder = new Decoder();
            boolean first = true;
            Header header;
            while ((header = bitstream.readFrame()) != null) {
                SampleBuffer samples = (SampleBuffer) decoder.decodeFrame(header, bitstream);
                if (first) {
                    rate = samples.getSampleFrequency();
                    channels = samples.getChannelCount();
                    first = false;
                }
                short[] buf = samples.getBuffer();
                int n = samples.getBufferLength();
                for (int i = 0; i < n; i++) {
                    out.write(buf[i] & 0xFF);
                    out.write((buf[i] >> 8) & 0xFF);
                }
                bitstream.closeFrame();
                if (out.size() > 64 * 1024 * 1024) break; // sanity limit (~6 min of audio)
            }
        } finally {
            try { bitstream.close(); } catch (Exception ignored) { }
        }
        if (out.size() == 0) return null;
        return new Pcm(out.toByteArray(), rate, channels);
    }

    private record Pcm(byte[] data, int sampleRate, int channels) {}
}
