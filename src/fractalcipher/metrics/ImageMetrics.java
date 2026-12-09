package fractalcipher.metrics;

import java.awt.image.BufferedImage;

public final class ImageMetrics {

    private static final double LN2 = Math.log(2.0);

    private ImageMetrics() {}

    // Коэффициент корреляции Пирсона между соседними по горизонтали пикселями (идеал почти 0)
    public static double correlationCoefficient(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        if (width < 2) return 0.0;

        int[] pixels = getPixels(image);
        int n = (width - 1) * height;
        double[] x = new double[n];
        double[] y = new double[n];

        int idx = 0;
        for (int row = 0; row < height; row++) {
            int rowOffset = row * width;
            for (int col = 0; col < width - 1; col++) {
                x[idx] = grayscale(pixels[rowOffset + col]);
                y[idx] = grayscale(pixels[rowOffset + col + 1]);
                idx++;
            }
        }

        double meanX = mean(x);
        double meanY = mean(y);

        double cov = 0, varX = 0, varY = 0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - meanX;
            double dy = y[i] - meanY;
            cov += dx * dy;
            varX += dx * dx;
            varY += dy * dy;
        }

        if (varX == 0 || varY == 0) return 0.0;
        return cov / Math.sqrt(varX * varY);
    }

    //Средняя энтропия Шеннона по каналам R, G, B (идеал почти 8)
    public static double entropy(BufferedImage image) {
        int[] pixels = getPixels(image);
        int[] histR = new int[256];
        int[] histG = new int[256];
        int[] histB = new int[256];

        for (int argb : pixels) {
            histR[(argb >> 16) & 0xFF]++;
            histG[(argb >> 8) & 0xFF]++;
            histB[argb & 0xFF]++;
        }

        double total = pixels.length;
        return (entropyFromHist(histR, total)
                + entropyFromHist(histG, total)
                + entropyFromHist(histB, total)) / 3.0;
    }

    private static double entropyFromHist(int[] hist, double total) {
        double sum = 0;
        for (int count : hist) {
            if (count > 0) {
                double p = count / total;
                sum -= p * Math.log(p);
            }
        }
        return sum / LN2;
    }

    // NPCR — процент изменившихся пикселей при изменении 1 бита оригинала (идеал > 99.6%)
    public static double npcr(BufferedImage image1, BufferedImage image2) {
        int[] p1 = getPixels(image1);
        int[] p2 = getPixels(image2);

        long changed = 0;
        for (int i = 0; i < p1.length; i++) {
            if (p1[i] != p2[i]) changed++;
        }
        return 100.0 * changed / p1.length;
    }

    // UACI — средняя интенсивность изменения яркости каналов (идеал ≈ 33.4%)
    public static double uaci(BufferedImage image1, BufferedImage image2) {
        int[] p1 = getPixels(image1);
        int[] p2 = getPixels(image2);

        double diffSum = 0;
        for (int i = 0; i < p1.length; i++) {
            int c1 = p1[i];
            int c2 = p2[i];
            diffSum += Math.abs(((c1 >> 16) & 0xFF) - ((c2 >> 16) & 0xFF));
            diffSum += Math.abs(((c1 >> 8) & 0xFF) - ((c2 >> 8) & 0xFF));
            diffSum += Math.abs((c1 & 0xFF) - (c2 & 0xFF));
        }
        return 100.0 * diffSum / (3.0 * p1.length * 255.0);
    }

    // MSE — среднеквадратичная ошибка между оригиналом и расшифрованным изображением (идеал = 0)
    public static double mse(BufferedImage original, BufferedImage decrypted) {
        int[] p1 = getPixels(original);
        int[] p2 = getPixels(decrypted);

        double sum = 0;
        for (int i = 0; i < p1.length; i++) {
            int c1 = p1[i];
            int c2 = p2[i];
            int dr = ((c1 >> 16) & 0xFF) - ((c2 >> 16) & 0xFF);
            int dg = ((c1 >> 8) & 0xFF) - ((c2 >> 8) & 0xFF);
            int db = (c1 & 0xFF) - (c2 & 0xFF);
            sum += dr * dr + dg * dg + db * db;
        }
        return sum / (p1.length * 3.0);
    }

    private static int[] getPixels(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        return image.getRGB(0, 0, w, h, null, 0, w);
    }

    private static int grayscale(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return (r + g + b) / 3;
    }

    private static double mean(double[] values) {
        double sum = 0;
        for (double v : values) sum += v;
        return sum / values.length;
    }
}
