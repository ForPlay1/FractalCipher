package fractalcipher.model.diffusion;

import java.util.Map;

public interface DiffusionSource {

    byte[] generateStream(final int length, final Map<String, Double> params);

    String getName();
}
