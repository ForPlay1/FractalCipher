package fractalcipher.model.permutation;

import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

public class SierpinskiPermutation implements PermutationSource {

    @Override
    public int[] generatePermutation(int length, Map<String, Double> params) {
        int width = params.getOrDefault("width", (double) length).intValue();
        int height = Math.max(1, length / width);
        long seed = params.getOrDefault("seed", 0.0).longValue();
        Random rnd = new Random(seed);
        boolean isParallel = params.getOrDefault("isParallel", 0.0) == 1.0;

        int shiftX = rnd.nextInt(Math.max(1, width));
        int shiftY = rnd.nextInt(Math.max(1, height));

        double[] values = new double[length];

        IntStream stream = IntStream.range(0, length);
        if (isParallel) {
            stream = stream.parallel();
        }

        stream.forEach(i -> {
            int row = i / width;
            int col = i % width;
            int x = (col + shiftX) % width;
            int y = (row + shiftY) % height;

            // Точки внутри ковра Серпинского удовлетворяют (x & y) == x; через XOR считаем расстояние до них
            int common = x & y;
            int distX = x ^ common;
            int distY = y ^ common;

            values[i] = distX + distY + (i * 1e-9);
        });

        return PermutationUtils.sortIndicesByValue(values, isParallel);
    }

    @Override
    public String getName() {
        return "sierpinski";
    }
}
