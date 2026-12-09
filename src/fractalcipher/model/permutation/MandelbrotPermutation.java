package fractalcipher.model.permutation;

import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

public class MandelbrotPermutation implements PermutationSource {

    private static final int DEFAULT_MAX_ITERATIONS = 300;
    private static final double ESCAPE_RADIUS = 2.0;

    @Override
    public int[] generatePermutation(int length, Map<String, Double> params) {
        int width = params.getOrDefault("width", (double) length).intValue();
        int height = Math.max(1, length / width);
        long seed = params.getOrDefault("seed", 0.0).longValue();
        Random rnd = new Random(seed);

        double reMin = params.getOrDefault("reMin", -2.0 - rnd.nextDouble() * 0.5);
        double reMax = params.getOrDefault("reMax", 1.0 + rnd.nextDouble() * 0.5);
        double imMin = params.getOrDefault("imMin", -1.5 - rnd.nextDouble() * 0.5);
        double imMax = params.getOrDefault("imMax", 1.5 + rnd.nextDouble() * 0.5);

        int maxIter = params.getOrDefault("maxIter",
                (double) (DEFAULT_MAX_ITERATIONS + rnd.nextInt(700))).intValue();
        boolean isParallel = params.getOrDefault("isParallel", 0.0) == 1.0;

        double[] values = new double[length];

        IntStream stream = IntStream.range(0, length);
        if (isParallel) {
            stream = stream.parallel();
        }

        stream.forEach(i -> {
            int row = i / width;
            int col = i % width;
            double cRe = reMin + (reMax - reMin) * col / width;
            double cIm = imMin + (imMax - imMin) * row / height;
            values[i] = smoothEscapeTime(cRe, cIm, maxIter);
        });

        return PermutationUtils.sortIndicesByValue(values, isParallel);
    }

    private double smoothEscapeTime(double cRe, double cIm, int maxIter) {
        // Отсекаем точки внутри главной кардиоиды и луковицы периода 2, чтобы не гонять цикл впустую
        double xMinusQuarter = cRe - 0.25;
        double ySquared = cIm * cIm;
        double q = xMinusQuarter * xMinusQuarter + ySquared;
        if (q * (q + xMinusQuarter) < 0.25 * ySquared) return maxIter;
        if ((cRe + 1.0) * (cRe + 1.0) + ySquared < 0.0625) return maxIter;

        double zRe = 0.0;
        double zIm = 0.0;
        int iterations = 0;
        double radiusSquared = ESCAPE_RADIUS * ESCAPE_RADIUS;

        while (iterations < maxIter) {
            double zRe2 = zRe * zRe;
            double zIm2 = zIm * zIm;
            if (zRe2 + zIm2 > radiusSquared) break;

            double nextZRe = zRe2 - zIm2 + cRe;
            double nextZIm = 2.0 * zRe * zIm + cIm;
            zRe = nextZRe;
            zIm = nextZIm;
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
        return "mandelbrot";
    }
}
