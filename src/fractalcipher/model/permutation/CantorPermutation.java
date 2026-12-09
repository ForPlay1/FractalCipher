package fractalcipher.model.permutation;

import java.util.Map;
import java.util.Random;

public class CantorPermutation implements PermutationSource {

    @Override
    public int[] generatePermutation(int length, Map<String, Double> params) {
        int width = params.getOrDefault("width", (double) length).intValue();
        int height = Math.max(1, length / width);
        long seed = params.getOrDefault("seed", 0.0).longValue();
        boolean isParallel = params.getOrDefault("isParallel", 0.0) == 1.0;
        Random rnd = new Random(seed);

        int rowShift = rnd.nextInt(Math.max(1, height));
        int colShift = rnd.nextInt(Math.max(1, width));

        double[] weights = new double[length];
        for (int i = 0; i < length; i++) {
            int row = (i / width + rowShift) % height;
            int col = (i % width + colShift) % width;

            long sum = row + col;
            long cantor = (sum * (sum + 1)) / 2 + col;
            // Добавляем малую поправку по индексу, чтобы избежать одинаковых весов при коллизиях
            weights[i] = cantor + (i * 1e-9);
        }

        return PermutationUtils.sortIndicesByValue(weights, isParallel);
    }

    @Override
    public String getName() {
        return "cantor";
    }
}
