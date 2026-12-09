package fractalcipher.domain;

import fractalcipher.exception.EncryptionFailedException;
import fractalcipher.model.diffusion.DiffusionSource;
import fractalcipher.model.permutation.PermutationSource;

import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class FractalChaosCipher extends Cipher {

    private final PermutationSource permutationSource;
    private final DiffusionSource diffusionSource;
    private final Map<String, Double> permutationParams;
    private final Map<String, Double> diffusionParams;
    private final EncryptionMode mode;

    private int width;
    private int height;
    private int[] pixels;
    private int[] permutation;

    private final int[] sbox1;
    private final int[] sbox2;
    private final int[] invSbox1;
    private final int[] invSbox2;

    public FractalChaosCipher(String id, String name,
                              PermutationSource permutationSource,
                              DiffusionSource diffusionSource) {
        this(id, name, permutationSource, diffusionSource,
                Collections.emptyMap(), Collections.emptyMap(), EncryptionMode.FULL);
    }

    public FractalChaosCipher(String id, String name,
                              PermutationSource permutationSource,
                              DiffusionSource diffusionSource,
                              Map<String, Double> permutationParams,
                              Map<String, Double> diffusionParams) {
        this(id, name, permutationSource, diffusionSource,
                permutationParams, diffusionParams, EncryptionMode.FULL);
    }

    public FractalChaosCipher(String id, String name,
                              PermutationSource permutationSource,
                              DiffusionSource diffusionSource,
                              Map<String, Double> permutationParams,
                              Map<String, Double> diffusionParams,
                              EncryptionMode mode) {
        super(id, name);
        this.permutationSource = permutationSource;
        this.diffusionSource = diffusionSource;
        this.permutationParams = permutationParams;
        this.diffusionParams = diffusionParams;
        this.mode = mode;

        if (mode == EncryptionMode.FULL) {
            long seed1 = diffusionParams.getOrDefault("sboxCbc1", 111.0).longValue();
            long seed2 = diffusionParams.getOrDefault("sboxCbc2", 222.0).longValue();
            this.sbox1 = buildSBox(seed1);
            this.sbox2 = buildSBox(seed2);
            this.invSbox1 = buildInverseSBox(this.sbox1);
            this.invSbox2 = buildInverseSBox(this.sbox2);
        } else {
            this.sbox1 = null;
            this.sbox2 = null;
            this.invSbox1 = null;
            this.invSbox2 = null;
        }
    }

    @Override
    protected void preprocess() {
        BufferedImage buffered = imageInput.getImage();
        width = buffered.getWidth();
        height = buffered.getHeight();
        pixels = buffered.getRGB(0, 0, width, height, null, 0, width);
        permutation = resolvePermutation(width, height);
    }

    @Override
    protected void process() {
        int[] scrambled = applyPermutation(pixels, permutation);
        byte[] stream = resolveDiffusionStream(pixels.length);
        pixels = applyDiffusionEncrypt(scrambled, stream);
    }

    @Override
    protected void postprocess() {
        BufferedImage result = toImage(pixels, width, height);
        imageOutput = new Image(
                imageInput.getId() + "_enc",
                imageInput.getName() + " (encrypted via " + getName() + " [" + mode + "])",
                result,
                estimateSize(result),
                imageInput.getFileType()
        );
    }

    @Override
    public void decrypt() {
        BufferedImage buffered = imageInput.getImage();
        int w = buffered.getWidth();
        int h = buffered.getHeight();
        int[] cipherPixels = buffered.getRGB(0, 0, w, h, null, 0, w);

        byte[] stream = resolveDiffusionStream(cipherPixels.length);
        int[] unDiffused = applyDiffusionDecrypt(cipherPixels, stream);

        int[] perm = resolvePermutation(w, h);
        int[] original = applyPermutation(unDiffused, invertPermutation(perm));

        BufferedImage result = toImage(original, w, h);
        imageOutput = new Image(
                imageInput.getId() + "_dec",
                imageInput.getName() + " (decrypted via " + getName() + " [" + mode + "])",
                result,
                estimateSize(result),
                imageInput.getFileType()
        );
    }

    private int[] resolvePermutation(int w, int h) {
        int totalPixels = w * h;
        if (mode == EncryptionMode.DIFFUSION_ONLY) {
            int[] identity = new int[totalPixels];
            for (int i = 0; i < totalPixels; i++) {
                identity[i] = i;
            }
            return identity;
        }

        Map<String, Double> params = new HashMap<>(permutationParams);
        params.put("width", (double) w);
        params.put("height", (double) h);
        try {
            return permutationSource.generatePermutation(totalPixels, params);
        } catch (EncryptionFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new EncryptionFailedException("Ошибка генерации перестановки: " + e.getMessage(), e);
        }
    }

    private byte[] resolveDiffusionStream(int pixelCount) {
        int streamLen = pixelCount * 8;
        if (mode == EncryptionMode.PERMUTATION_ONLY) {
            return new byte[streamLen];
        }
        try {
            return diffusionSource.generateStream(streamLen, diffusionParams);
        } catch (EncryptionFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new EncryptionFailedException("Ошибка генерации потока диффузии: " + e.getMessage(), e);
        }
    }

    private int[] applyPermutation(int[] src, int[] perm) {
        int[] result = new int[src.length];
        for (int i = 0; i < src.length; i++) {
            result[i] = src[perm[i]];
        }
        return result;
    }

    private int[] invertPermutation(int[] perm) {
        int[] inverse = new int[perm.length];
        for (int i = 0; i < perm.length; i++) {
            inverse[perm[i]] = i;
        }
        return inverse;
    }

    private int[] buildSBox(long seed) {
        int[] sbox = new int[256];
        for (int i = 0; i < 256; i++) sbox[i] = i;
        Random rnd = new Random(seed);
        for (int i = 255; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = sbox[i];
            sbox[i] = sbox[j];
            sbox[j] = tmp;
        }
        return sbox;
    }

    private int[] buildInverseSBox(int[] sbox) {
        int[] inv = new int[256];
        for (int i = 0; i < 256; i++) inv[sbox[i]] = i;
        return inv;
    }

    private int[] applyDiffusionEncrypt(int[] srcPixels, byte[] stream) {
        byte[] ch = unpackArgb(srcPixels);
        int len = ch.length;

        if (mode == EncryptionMode.FULL) {
            int prev = 0;
            for (int i = 0; i < len; i++) {
                int s = stream[i] & 0xFF;
                int c = sbox1[((ch[i] & 0xFF) + s + prev) & 0xFF];
                ch[i] = (byte) c;
                prev = c;
            }

            prev = 0;
            for (int i = len - 1; i >= 0; i--) {
                int s = stream[len + i] & 0xFF;
                int c = sbox2[((ch[i] & 0xFF) + s + prev) & 0xFF];
                ch[i] = (byte) c;
                prev = c;
            }
        } else {
            for (int i = 0; i < len; i++) {
                ch[i] = (byte) ((ch[i] & 0xFF) ^ (stream[i] & 0xFF));
            }
        }

        return packArgb(ch);
    }

    private int[] applyDiffusionDecrypt(int[] srcPixels, byte[] stream) {
        byte[] ch = unpackArgb(srcPixels);
        int len = ch.length;

        if (mode == EncryptionMode.FULL) {
            int prev = 0;
            for (int i = len - 1; i >= 0; i--) {
                int s = stream[len + i] & 0xFF;
                int cEnc = ch[i] & 0xFF;
                ch[i] = (byte) ((invSbox2[cEnc] - s - prev) & 0xFF);
                prev = cEnc;
            }

            prev = 0;
            for (int i = 0; i < len; i++) {
                int s = stream[i] & 0xFF;
                int cEnc = ch[i] & 0xFF;
                ch[i] = (byte) ((invSbox1[cEnc] - s - prev) & 0xFF);
                prev = cEnc;
            }
        } else {
            for (int i = 0; i < len; i++) {
                ch[i] = (byte) ((ch[i] & 0xFF) ^ (stream[i] & 0xFF));
            }
        }

        return packArgb(ch);
    }

    private static byte[] unpackArgb(int[] argbPixels) {
        byte[] ch = new byte[argbPixels.length * 4];
        for (int i = 0; i < argbPixels.length; i++) {
            int argb = argbPixels[i];
            ch[i * 4]     = (byte) ((argb >> 24) & 0xFF);
            ch[i * 4 + 1] = (byte) ((argb >> 16) & 0xFF);
            ch[i * 4 + 2] = (byte) ((argb >> 8)  & 0xFF);
            ch[i * 4 + 3] = (byte) ( argb        & 0xFF);
        }
        return ch;
    }

    private static int[] packArgb(byte[] ch) {
        int n = ch.length / 4;
        int[] pixels = new int[n];
        for (int i = 0; i < n; i++) {
            pixels[i] = ((ch[i * 4]     & 0xFF) << 24)
                    | ((ch[i * 4 + 1] & 0xFF) << 16)
                    | ((ch[i * 4 + 2] & 0xFF) << 8)
                    |  (ch[i * 4 + 3] & 0xFF);
        }
        return pixels;
    }

    private static BufferedImage toImage(int[] pixels, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    private static long estimateSize(BufferedImage image) {
        return (long) image.getWidth() * image.getHeight() * 4;
    }
}