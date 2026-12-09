package fractalcipher.model.permutation;

import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

public class BurningShipPermutation implements PermutationSource {

    private static final int DEFAULT_MAX_ITERATIONS = 300;
    private static final double ESCAPE_RADIUS = 2.0;

    @Override
    public int[] generatePermutation(int length, Map<String, Double> params) {
        int width = params.getOrDefault("width", (double) length).intValue();
        int height = Math.max(1, length / width);
        long seed = params.getOrDefault("seed", 0.0).longValue();
        Random rnd = new Random(seed);

        double reMin = params.getOrDefault("reMin", -2.5 - rnd.nextDouble() * 0.5);
        double reMax = params.getOrDefault("reMax", 1.0 + rnd.nextDouble() * 0.5);
        double imMin = params.getOrDefault("imMin", -2.0 - rnd.nextDouble() * 0.5);
        double imMax = params.getOrDefault("imMax", 1.0 + rnd.nextDouble() * 0.5);

        double cRe = params.getOrDefault("cRe", -1.8 + rnd.nextDouble() * 1.0);
        double cIm = params.getOrDefault("cIm", -0.1 + rnd.nextDouble() * 0.3);

        int maxIter = params.getOrDefault("maxIter",
                (double) (DEFAULT_MAX_ITERATIONS + rnd.nextInt(700))).intValue();
        boolean isParallel = params.getOrDefault("isParallel", 0.0) == 1.0;

        double[] values = new double[length];

        IntStream stream = IntStream.range(1, length);
        if (isParallel) {
            stream = stream.parallel();
        }

        stream.forEach(i -> {
            int row = i / width;
            int col = i % width;
            double zRe0 = reMin + (reMax - reMin) * col / width;
            double zIm0 = imMin + (imMax - imMin) * row / height;
            values[i] = smoothEscapeTime(zRe0, zIm0, cRe, cIm, maxIter);
        });

        return PermutationUtils.sortIndicesByValue(values, isParallel);
    }

    private double smoothEscapeTime(double zRe, double zIm, double cRe, double cIm, int maxIter) {
        int iterations = 0;
        double radiusSquared = ESCAPE_RADIUS * ESCAPE_RADIUS;

        while (iterations < maxIter) {
            if (zRe * zRe + zIm * zIm > radiusSquared) break;

            double absZRe = Math.abs(zRe);
            double absZIm = Math.abs(zIm);
            zRe = absZRe * absZRe - absZIm * absZIm + cRe;
            zIm = 2.0 * absZRe * absZIm + cIm;
            iterations++;
        }

        if (iterations < maxIter) {
            double absZ = Math.sqrt(zRe * zRe + zIm * zIm);
            if (absZ > 1.0) {
                double nu = Math.log(Math.log(absZ) / Math.log(2.0)) / Math.log(2.0);
                return iterations + 1.0 - nu;
            }
        }
        return iterations;
    }

    @Override
    public String getName() {
        return "burning ship";
    }
}
