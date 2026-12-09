package fractalcipher.model.diffusion;

import fractalcipher.exception.EncryptionFailedException;

import java.util.Map;
import java.util.Random;

public class HenonMapDiffusion implements DiffusionSource {

    private static final int BURN_IN = 1000;
    private static final int MAX_START_ATTEMPTS = 100;

    @Override
    public byte[] generateStream(final int length, final Map<String, Double> params) {
        final long seed = params.getOrDefault("seed", 0.0).longValue();
        final Random rnd = new Random(seed);
        final double a = params.getOrDefault("a", 1.3 + DiffusionUtils.randomCord(rnd) * 0.1);
        final double b = params.getOrDefault("b", 0.2 + DiffusionUtils.randomCord(rnd) * 0.2);

        final double x0 = params.getOrDefault("x0", -1.0 + DiffusionUtils.randomCord(rnd) * 2.0);
        final double y0 = params.getOrDefault("y0", -0.3 + DiffusionUtils.randomCord(rnd) * 0.6);

        final long sboxSeed = params.getOrDefault("sboxSeed", 0.0).longValue();

        final double[] burned = {x0, y0};
        for (int i = 0; i < BURN_IN; i++) {
            step(burned, a, b);
        }

        final long keyBits = DiffusionUtils.keyBits(x0, y0, a, b);

        final byte[] stream = DiffusionUtils.chainTwoPassParallel(length, chunk -> {
            final double[] state = (chunk == 0)
                    ? burned.clone()
                    : chunkStart(keyBits, chunk, a, b);
            return () -> {
                step(state, a, b);
                return DiffusionUtils.fracByte(state[0]) ^ DiffusionUtils.fracByte(state[1]);
            };
        });

        DiffusionUtils.applySBox(stream, sboxSeed);
        return stream;
    }

    // Часть траекторий Хенона уходит в бесконечность, поэтому перебираем стартовые точки пока не найдём устойчивую
    private static double[] chunkStart(final long keyBits, final int chunk,
                                       final double a, final double b) {
        final Random cr = DiffusionUtils.chunkRandom(keyBits, chunk);
        for (int attempt = 0; attempt < MAX_START_ATTEMPTS; attempt++) {
            final double[] st = {
                    DiffusionUtils.randomCord(cr) - 0.5,
                    DiffusionUtils.randomCord(cr) - 0.5
            };
            try {
                for (int i = 0; i < BURN_IN; i++) {
                    step(st, a, b);
                }
                return st;
            } catch (EncryptionFailedException ignored) {
            }
        }
        throw new EncryptionFailedException(
                "Не удалось подобрать стартовую точку блока для карты Хенона — проверьте параметры a, b");
    }

    private static void step(final double[] state, final double a, final double b) {
        final double x = state[0];
        final double y = state[1];
        final double nx = 1.0 - a * x * x + y;
        final double ny = b * x;

        if (Double.isNaN(nx) || Double.isInfinite(nx) || Math.abs(nx) > 1e6) {
            throw new EncryptionFailedException(
                    "Траектория карты Хенона разошлась — проверьте параметры a, b, x0, y0");
        }

        state[0] = nx;
        state[1] = ny;
    }

    @Override
    public String getName() {
        return "henon";
    }
}
