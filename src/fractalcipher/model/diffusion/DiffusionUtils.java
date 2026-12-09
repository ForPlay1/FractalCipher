package fractalcipher.model.diffusion;

import fractalcipher.exception.EncryptionFailedException;

import java.util.Random;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;

final class DiffusionUtils {

    // Фиксированный размер блока: не привязываем к числу ядер, иначе на разных ПК получится разный шифротекст
    static final int CHUNK = 1 << 16;

    private DiffusionUtils() {}

    interface Deriv {
        void apply(final double[] s, final double[] out);
    }

    // Берём дробную часть после умножения на 1e6, чтобы отсечь предсказуемые старшие разряды
    static int fracByte(final double v) {
        final double scaled = Math.abs(v) * 1e6;
        final double frac = scaled - Math.floor(scaled);
        return ((int) (frac * 256)) & 0xFF;
    }

    // Исключаем ноль, так как для некоторых карт (0, 0) — неподвижная точка
    static double randomCord(final Random rnd) {
        long bits;
        do {
            bits = rnd.nextLong() >>> 11;
        } while (bits == 0);
        return bits / (double) (1L << 53);
    }

    static long randomLong(final Random rnd) {
        long v;
        do {
            v = rnd.nextLong() >>> 1;
        } while (v == 0);
        return v;
    }

    static byte[] chainTwoPass(final int length, final IntSupplier next) {
        final byte[] stream = new byte[length];

        byte prev = 0;
        for (int i = 0; i < length; i++) {
            stream[i] = (byte) (next.getAsInt() ^ prev);
            prev = stream[i];
        }

        prev = 0;
        for (int i = length - 1; i >= 0; i--) {
            stream[i] = (byte) (stream[i] ^ next.getAsInt() ^ prev);
            prev = stream[i];
        }

        return stream;
    }

    // Считаем блоки траектории параллельно, а сцепление делаем последовательно поверх готового массива
    static byte[] chainTwoPassParallel(final int length, final IntFunction<IntSupplier> chunkSource) {
        if (length > Integer.MAX_VALUE / 2) {
            throw new EncryptionFailedException("Слишком большой размер потока диффузии: " + length);
        }
        final int total = 2 * length;
        final byte[] raw = new byte[total];
        final int chunks = (total + CHUNK - 1) / CHUNK;

        IntStream.range(0, chunks).parallel().forEach(chunk -> {
            final IntSupplier gen = chunkSource.apply(chunk);
            final int from = chunk * CHUNK;
            final int to = Math.min(total, from + CHUNK);
            for (int i = from; i < to; i++) {
                raw[i] = (byte) gen.getAsInt();
            }
        });

        final byte[] stream = new byte[length];

        byte prev = 0;
        for (int i = 0; i < length; i++) {
            stream[i] = (byte) (raw[i] ^ prev);
            prev = stream[i];
        }

        prev = 0;
        for (int i = length - 1; i >= 0; i--) {
            stream[i] = (byte) (stream[i] ^ raw[length + (length - 1 - i)] ^ prev);
            prev = stream[i];
        }

        return stream;
    }

    static long mix64(final long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    static long keyBits(final double... values) {
        long h = 0x9E3779B97F4A7C15L;
        for (final double v : values) {
            h = mix64(h ^ Double.doubleToLongBits(v));
        }
        return h;
    }

    static Random chunkRandom(final long keyBits, final int chunk) {
        return new Random(mix64(keyBits + 0x9E3779B97F4A7C15L * (chunk + 1L)));
    }

    static void applySBox(final byte[] stream, final long seed) {
        if (seed == 0L) return;

        final int[] sbox = new int[256];
        for (int i = 0; i < 256; i++) sbox[i] = i;
        final Random rnd = new Random(seed);
        for (int i = 255; i > 0; i--) {
            final int j = rnd.nextInt(i + 1);
            final int tmp = sbox[i];
            sbox[i] = sbox[j];
            sbox[j] = tmp;
        }

        for (int i = 0; i < stream.length; i++) {
            stream[i] = (byte) sbox[stream[i] & 0xFF];
        }
    }

    static double[][] newRk4Work(final int n) {
        return new double[5][n];
    }

    static void rk4(final double[] s, final double dt, final Deriv f) {
        rk4(s, dt, f, newRk4Work(s.length));
    }

    static void rk4(final double[] s, final double dt, final Deriv f, final double[][] work) {
        final int n = s.length;
        final double[] k1 = work[0];
        final double[] k2 = work[1];
        final double[] k3 = work[2];
        final double[] k4 = work[3];
        final double[] tmp = work[4];

        f.apply(s, k1);
        for (int i = 0; i < n; i++) tmp[i] = s[i] + 0.5 * dt * k1[i];
        f.apply(tmp, k2);
        for (int i = 0; i < n; i++) tmp[i] = s[i] + 0.5 * dt * k2[i];
        f.apply(tmp, k3);
        for (int i = 0; i < n; i++) tmp[i] = s[i] + dt * k3[i];
        f.apply(tmp, k4);

        for (int i = 0; i < n; i++) {
            s[i] += dt / 6.0 * (k1[i] + 2 * k2[i] + 2 * k3[i] + k4[i]);
            if (Double.isNaN(s[i]) || Double.isInfinite(s[i]) || Math.abs(s[i]) > 1e6) {
                throw new EncryptionFailedException(
                        "Траектория системы разошлась — проверьте параметры и начальные условия");
            }
        }
    }
}
