package fractalcipher.model.diffusion;

import fractalcipher.exception.InvalidConfigurationException;

import java.util.Map;
import java.util.Random;

public class TentMapDiffusion implements DiffusionSource {

    private static final int BURN_IN = 1000;

    @Override
    public byte[] generateStream(final int length, final Map<String, Double> params) {
        final long seed = params.getOrDefault("seed", 0.0).longValue();
        final Random rnd = new Random(seed);
        final double mu = params.getOrDefault("mu", DiffusionUtils.randomCord(rnd) + 1.0);
        if (!(mu >= 1.0 && mu <= 2.0)) {
            throw new InvalidConfigurationException(
                    "Параметр mu тент-карты должен быть в интервале (1; 2), получено: " + mu);
        }

        final double x0 = params.getOrDefault("x0", DiffusionUtils.randomCord(rnd));
        if (!(x0 >= 0.0 && x0 <= 1.0)) {
            throw new InvalidConfigurationException(
                    "Начальное значение x0 тент-карты должно быть в интервале (0; 1), получено: " + x0);
        }

        final long sboxSeed = params.getOrDefault("sboxSeed", 0.0).longValue();

        final double burned = burnIn(x0, mu);
        final long keyBits = DiffusionUtils.keyBits(x0, mu);

        final byte[] stream = DiffusionUtils.chainTwoPassParallel(length, chunk -> {
            final double[] x = {chunk == 0
                    ? burned
                    : burnIn(DiffusionUtils.randomCord(DiffusionUtils.chunkRandom(keyBits, chunk)), mu)};
            return () -> {
                x[0] = step(x[0], mu);
                return DiffusionUtils.fracByte(x[0]);
            };
        });

        DiffusionUtils.applySBox(stream, sboxSeed);
        return stream;
    }

    private static double burnIn(final double start, final double mu) {
        double x = start;
        for (int i = 0; i < BURN_IN; i++) {
            x = step(x, mu);
        }
        return x;
    }

    private static double step(final double x, final double mu) {
        final double nx = (x < 0.5) ? mu * x : mu * (1.0 - x);
        // Подмешиваем константу при уходе к нулю из-за погрешности double, чтобы поток не залипал
        return (nx <= 1e-12) ? 0.123456789 : nx;
    }

    @Override
    public String getName() {
        return "tent";
    }
}
