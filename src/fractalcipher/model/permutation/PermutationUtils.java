package fractalcipher.model.permutation;

import java.util.Arrays;

final class PermutationUtils {

    private PermutationUtils() {}

    // Упаковываем double-вес в старшие 32 бита long, а индекс в младшие,
    // чтобы сортировать примитивный массив без boxing в Double
    static int[] sortIndicesByValue(double[] values, boolean isParallel) {
        int n = values.length;
        long[] packed = new long[n];
        for (int i = 0; i < n; i++) {
            long bits = Double.doubleToLongBits(values[i]);
            if (bits < 0) bits ^= 0x7FFFFFFFFFFFFFFFL;
            packed[i] = (bits & 0xFFFFFFFF00000000L) | (i & 0xFFFFFFFFL);
        }

        if (isParallel) {
            Arrays.parallelSort(packed);
        } else {
            Arrays.sort(packed);
        }

        int[] result = new int[n];
        for (int i = 0; i < n; i++) {
            result[i] = (int) (packed[i] & 0xFFFFFFFFL);
        }
        return result;
    }
}
