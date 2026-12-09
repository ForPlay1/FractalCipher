package fractalcipher.model.diffusion;

import java.util.Map;

/**
 * Нулевой поток — используется только в бенчмарках для замера чистой перестановки.
 */
public class NullDiffusion implements DiffusionSource {

    @Override
    public byte[] generateStream(final int length, final Map<String, Double> params) {
        return new byte[length];
    }

    @Override
    public String getName() {
        return "null";
    }
}
