package fractalcipher.model.diffusion;

import java.util.Map;
import java.util.Random;

public class RosslerDiffusion implements DiffusionSource {

    private static final double DT = 0.02;
    private static final int STEPS_PER_SAMPLE = 3;
    private static final int BURN_IN_STEPS = 3000;

    @Override
    public byte[] generateStream(final int length, final Map<String, Double> params) {
        final double a = params.getOrDefault("a", 0.2);
        final double b = params.getOrDefault("b", 0.2);
        final double c = params.getOrDefault("c", 5.7);

        final long seed = params.getOrDefault("seed", 0.0).longValue();
        final Random rnd = new Random(seed);

        final double x0 = params.containsKey("x0") ? params.get("x0") : DiffusionUtils.randomCord(rnd) * 2 - 1;
        final double y0 = params.containsKey("y0") ? params.get("y0") : DiffusionUtils.randomCord(rnd) * 2 - 1;
        final double z0 = params.containsKey("z0") ? params.get("z0") : DiffusionUtils.randomCord(rnd) * 2;

        final DiffusionUtils.Deriv f = (final double[] st, final double[] out) -> {
            out[0] = -st[1] - st[2];
            out[1] = st[0] + a * st[1];
            out[2] = b + st[2] * (st[0] - c);
        };

        final long sboxSeed = params.getOrDefault("sboxSeed", 0.0).longValue();

        final double[] burned = {x0, y0, z0};
        final double[][] burnWork = DiffusionUtils.newRk4Work(3);
        for (int i = 0; i < BURN_IN_STEPS; i++) {
            DiffusionUtils.rk4(burned, DT, f, burnWork);
        }

        final long keyBits = DiffusionUtils.keyBits(x0, y0, z0, a, b, c);

        final byte[] stream = DiffusionUtils.chainTwoPassParallel(length, chunk -> {
            final double[][] work = DiffusionUtils.newRk4Work(3);
            final double[] s;
            if (chunk == 0) {
                s = burned.clone();
            } else {
                final Random cr = DiffusionUtils.chunkRandom(keyBits, chunk);
                s = new double[]{
                        DiffusionUtils.randomCord(cr) * 2 - 1,
                        DiffusionUtils.randomCord(cr) * 2 - 1,
                        DiffusionUtils.randomCord(cr) * 2
                };
                for (int i = 0; i < BURN_IN_STEPS; i++) {
                    DiffusionUtils.rk4(s, DT, f, work);
                }
            }
            return () -> {
                for (int j = 0; j < STEPS_PER_SAMPLE; j++) {
                    DiffusionUtils.rk4(s, DT, f, work);
                }
                return DiffusionUtils.fracByte(s[0])
                        ^ DiffusionUtils.fracByte(s[1])
                        ^ DiffusionUtils.fracByte(s[2]);
            };
        });

        DiffusionUtils.applySBox(stream, sboxSeed);
        return stream;
    }

    @Override
    public String getName() {
        return "rossler";
    }
}
