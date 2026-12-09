package fractalcipher.metrics;

import fractalcipher.domain.EncryptionMode;
import fractalcipher.domain.FractalChaosCipher;
import fractalcipher.domain.Image;
import fractalcipher.model.KeyDerivation;
import fractalcipher.model.diffusion.DiffusionSource;
import fractalcipher.model.diffusion.DiffusionSourceFactory;
import fractalcipher.model.diffusion.NullDiffusion;
import fractalcipher.model.permutation.IdentityPermutation;
import fractalcipher.model.permutation.PermutationSource;
import fractalcipher.model.permutation.PermutationSourceFactory;
import fractalcipher.utils.AppLogger;

import java.awt.image.BufferedImage;
import java.util.*;

public final class BenchmarkRunner {

    private BenchmarkRunner() {}

    public static List<BenchmarkResult> runPermutationOnly(PermutationSourceFactory pf,
                                                           Image originalImage,
                                                           byte[] masterKey,
                                                           int keySeed) {
        DiffusionSource nullDiff = new NullDiffusion();
        return run(
                pf.availableNames(),
                List.of(nullDiff.getName()),
                pf::get,
                name -> nullDiff,
                originalImage,
                EncryptionMode.PERMUTATION_ONLY,
                masterKey,
                keySeed
        );
    }

    public static List<BenchmarkResult> runDiffusionOnly(DiffusionSourceFactory df,
                                                         Image originalImage,
                                                         byte[] masterKey,
                                                         int keySeed) {
        PermutationSource identityPerm = new IdentityPermutation();
        return run(
                List.of(identityPerm.getName()),
                df.availableNames(),
                name -> identityPerm,
                df::get,
                originalImage,
                EncryptionMode.DIFFUSION_ONLY,
                masterKey,
                keySeed
        );
    }

    public static List<BenchmarkResult> runFull(PermutationSourceFactory pf,
                                                DiffusionSourceFactory df,
                                                Image originalImage,
                                                byte[] masterKey,
                                                int keySeed) {
        return run(
                pf.availableNames(),
                df.availableNames(),
                pf::get,
                df::get,
                originalImage,
                EncryptionMode.FULL,
                masterKey,
                keySeed
        );
    }

    private static List<BenchmarkResult> run(Collection<String> permutationNames,
                                             Collection<String> diffusionNames,
                                             java.util.function.Function<String, PermutationSource> permProvider,
                                             java.util.function.Function<String, DiffusionSource> diffProvider,
                                             Image originalImage,
                                             EncryptionMode mode,
                                             byte[] masterKey,
                                             int keySeed) {
        Image modifiedImage = withOnePixelFlipped(originalImage);

        List<String[]> pairs = new ArrayList<>();
        for (String p : permutationNames) {
            for (String d : diffusionNames) {
                pairs.add(new String[]{p, d});
            }
        }

        List<BenchmarkResult> results = Collections.synchronizedList(new ArrayList<>());

        pairs.parallelStream().forEach(pair -> {
            String permName = pair[0];
            String diffName = pair[1];
            try {
                Map<String, Double> permParams = Map.of(
                        "seed", (double) KeyDerivation.deriveLong(masterKey, "permutation:" + permName)
                );

                Map<String, Double> diffParams = Map.of(
                        "x0", KeyDerivation.deriveDouble(masterKey, "diffusion:" + diffName + ":x0"),
                        "sboxSeed", (double) KeyDerivation.deriveLong(masterKey, "diffusion:" + diffName + ":sbox"),
                        "sboxCbc1", (double) KeyDerivation.deriveLong(masterKey, "diffusion:" + diffName + ":cbc1"),
                        "sboxCbc2", (double) KeyDerivation.deriveLong(masterKey, "diffusion:" + diffName + ":cbc2")
                );

                FractalChaosCipher cipher = new FractalChaosCipher(
                        "bench", permName + "+" + diffName,
                        permProvider.apply(permName),
                        diffProvider.apply(diffName),
                        permParams, diffParams, mode
                );

                long start = System.currentTimeMillis();
                cipher.setImageInput(originalImage);
                cipher.encrypt();
                Image encrypted = cipher.getImageOutput();
                long elapsed = System.currentTimeMillis() - start;

                cipher.setImageInput(modifiedImage);
                cipher.encrypt();
                Image encryptedModified = cipher.getImageOutput();

                cipher.setImageInput(encrypted);
                cipher.decrypt();
                Image decrypted = cipher.getImageOutput();

                results.add(new BenchmarkResult(
                        originalImage.getName(),
                        originalImage.isBlackAndWhite(),
                        originalImage.getResolution(),
                        keySeed,
                        permName,
                        diffName,
                        elapsed,
                        ImageMetrics.correlationCoefficient(encrypted.getImage()),
                        ImageMetrics.entropy(encrypted.getImage()),
                        ImageMetrics.npcr(encrypted.getImage(), encryptedModified.getImage()),
                        ImageMetrics.uaci(encrypted.getImage(), encryptedModified.getImage()),
                        ImageMetrics.mse(originalImage.getImage(), decrypted.getImage())
                ));
            } catch (Exception e) {
                AppLogger.warning(String.format("Пропущена пара [seed=%d] %s + %s: %s",
                        keySeed, permName, diffName, e.getMessage()));
            }
        });

        return results;
    }

    private static Image withOnePixelFlipped(Image image) {
        BufferedImage buffered = image.getImage();
        int width = buffered.getWidth();
        int height = buffered.getHeight();

        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        copy.setRGB(0, 0, width, height,
                buffered.getRGB(0, 0, width, height, null, 0, width), 0, width);

        copy.setRGB(0, 0, copy.getRGB(0, 0) ^ 1);
        return new Image(image.getId() + "_flip", image.getName(),
                copy, image.getSize(), image.getFileType());
    }
}
