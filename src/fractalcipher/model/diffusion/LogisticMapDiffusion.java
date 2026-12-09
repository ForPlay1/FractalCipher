package fractalcipher.model.diffusion;

import java.util.Map;
import java.util.Random;

public class LogisticMapDiffusion implements DiffusionSource {

    @Override
    public byte[] generateStream(final int length, final Map<String, Double> params) {
        final double r = params.getOrDefault("r", 3.99);
        final long seed = params.getOrDefault("seed", 0.0).longValue();
        final Random rnd = new Random(seed);

        final double x0 = params.getOrDefault("x0", DiffusionUtils.randomCord(rnd));
        final long sboxSeed = params.getOrDefault("sboxSeed", 0.0).longValue();

        final long keyBits = DiffusionUtils.keyBits(x0, r);

        final byte[] stream = DiffusionUtils.chainTwoPassParallel(length, chunk -> {
            final double[] x = {chunk == 0
                    ? x0
                    : DiffusionUtils.randomCord(DiffusionUtils.chunkRandom(keyBits, chunk))};
            return () -> {
                x[0] = r * x[0] * (1 - x[0]);
                return ((int) (x[0] * 256)) & 0xFF;
            };
        });

        DiffusionUtils.applySBox(stream, sboxSeed);
        return stream;
    }

    @Override
    public String getName() {
        return "logistic";
    }
}
