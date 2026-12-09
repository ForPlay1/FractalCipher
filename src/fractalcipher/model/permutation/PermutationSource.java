package fractalcipher.model.permutation;

import java.util.Map;

public interface PermutationSource {

    int[] generatePermutation(int length, Map<String, Double> params);

    String getName();
}
