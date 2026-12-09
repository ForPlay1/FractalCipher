package fractalcipher.metrics;

public class BenchmarkResult {

    public final String imageName;

    public final boolean blackAndWhite;

    public final String resolution;

    public final int keySeed;

    public final String permutationName;

    public final String diffusionName;

    public final long encryptionTimeMs;

    // Коэффициент корреляции соседних пикселей шифротекста (идеал — около 0)
    public final double correlation;

    // Энтропия Шеннона шифротекста (идеал — около 8 для 8-битного канала)
    public final double entropy;

    // NPCR между двумя шифротекстами с разницей в 1 пиксель (идеал — > 99.6%)
    public final double npcr;

    // UACI между теми же шифротекстами (идеал — около 33.4%)
    public final double uaci;

    // MSE между оригиналом и расшифрованным изображением (идеал — 0)
    public final double mse;

    public BenchmarkResult(String imageName,boolean blackAndWhite,String resolution,int keySeed,String permutationName, String diffusionName, long encryptionTimeMs,
                           double correlation, double entropy, double npcr, double uaci, double mse) {
        this.imageName = imageName;
        this.blackAndWhite = blackAndWhite;
        this.resolution = resolution;
        this.keySeed = keySeed;
        this.permutationName = permutationName;
        this.diffusionName = diffusionName;
        this.encryptionTimeMs = encryptionTimeMs;
        this.correlation = correlation;
        this.entropy = entropy;
        this.npcr = npcr;
        this.uaci = uaci;
        this.mse = mse;
    }

    public String toCsvRow() {
        return String.format(java.util.Locale.US,
                "%s,%s,%s,%d,%s,%s,%d,%.4f,%.4f,%.2f,%.2f,%.4f",
                imageName,
                blackAndWhite,
                resolution,
                keySeed,
                permutationName, diffusionName,
                encryptionTimeMs, correlation, entropy, npcr, uaci, mse);
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.US,
                "key=%-2d | %-12s + %-10s | %-3s %-9s | %6d ms | corr=%7.4f | entropy=%.4f | NPCR=%6.2f%% | UACI=%6.2f%% | MSE=%.4f",
                keySeed,
                permutationName, diffusionName,
                blackAndWhite ? "B/W" : "RGB",
                resolution,
                encryptionTimeMs, correlation, entropy, npcr, uaci, mse);
    }
}