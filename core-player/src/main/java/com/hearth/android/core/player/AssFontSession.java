package com.hearth.android.core.player;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.CRC32;

final class AssFontSession {
    static final int MAX_SINGLE_FONT_BYTES = 16 * 1024 * 1024;
    static final long MAX_TOTAL_FONT_BYTES = 64L * 1024L * 1024L;

    interface NativeSink {
        void addFont(String name, byte[] data);

        void release();
    }

    private final NativeSink sink;
    private final int maxSingleFontBytes;
    private final long maxTotalFontBytes;
    private final AtomicBoolean retired = new AtomicBoolean(false);
    private final Object lock = new Object();
    private final Set<FontFingerprint> loadedFonts = new HashSet<>();
    private long loadedFontBytes = 0L;
    private long mediaGeneration = 0L;

    AssFontSession(NativeSink sink) {
        this(sink, MAX_SINGLE_FONT_BYTES, MAX_TOTAL_FONT_BYTES);
    }

    AssFontSession(NativeSink sink, int maxSingleFontBytes, long maxTotalFontBytes) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.maxSingleFontBytes = maxSingleFontBytes;
        this.maxTotalFontBytes = maxTotalFontBytes;
    }

    boolean isRetired() {
        return retired.get();
    }

    long currentMediaGeneration() {
        synchronized (lock) {
            return mediaGeneration;
        }
    }

    int maxSingleFontBytes() {
        return maxSingleFontBytes;
    }

    long remainingFontBudgetBytes() {
        synchronized (lock) {
            if (retired.get()) return 0L;
            return Math.max(0L, maxTotalFontBytes - loadedFontBytes);
        }
    }

    boolean addFontIfCurrent(long expectedGeneration, String name, byte[] data) {
        if (!isLoadable(name, data)) return false;
        FontFingerprint fingerprint = FontFingerprint.of(name, data);
        synchronized (lock) {
            if (retired.get()
                    || expectedGeneration != mediaGeneration
                    || loadedFontBytes + data.length > maxTotalFontBytes
                    || loadedFonts.contains(fingerprint)) {
                return false;
            }
            sink.addFont(name, data);
            loadedFonts.add(fingerprint);
            loadedFontBytes += data.length;
            return true;
        }
    }

    private boolean isLoadable(String name, byte[] data) {
        return name != null && !name.isEmpty()
                && data != null && data.length > 0 && data.length <= maxSingleFontBytes;
    }

    void retire() {
        if (!retired.compareAndSet(false, true)) return;
        synchronized (lock) {
            mediaGeneration += 1L;
            loadedFonts.clear();
            loadedFontBytes = 0L;
            sink.release();
        }
    }

    private static final class FontFingerprint {
        private final String name;
        private final int length;
        private final long crc32;

        private FontFingerprint(String name, int length, long crc32) {
            this.name = name;
            this.length = length;
            this.crc32 = crc32;
        }

        static FontFingerprint of(String name, byte[] data) {
            CRC32 crc = new CRC32();
            crc.update(data, 0, data.length);
            return new FontFingerprint(name, data.length, crc.getValue());
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof FontFingerprint)) return false;
            FontFingerprint that = (FontFingerprint) other;
            return length == that.length
                    && crc32 == that.crc32
                    && name.equals(that.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, length, crc32);
        }
    }
}
