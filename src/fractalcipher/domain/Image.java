package fractalcipher.domain;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class Image {

    private static final int CHANNEL_THRESHOLD = 8;
    private static final double COLORFUL_PIXEL_RATIO = 0.01;

    private final String id;
    private final String name;
    private final BufferedImage image;
    private final long size;
    private final String fileType;
    private final String resolution;
    private final boolean blackAndWhite;

    public Image(String id, String name, BufferedImage image, long size, String fileType) {
        this.id = id;
        this.name = name;
        this.image = image;
        this.size = size;
        this.fileType = fileType;
        this.resolution = image.getWidth() + "x" + image.getHeight();
        this.blackAndWhite = detectBlackAndWhite(image);
    }

    public static Image loadFromFile(String id, String name, File file) throws IOException {
        BufferedImage bufferedImage = ImageIO.read(file);
        if (bufferedImage == null) {
            throw new IOException("Файл не распознан как изображение: " + file.getName());
        }
        return new Image(id, name, bufferedImage, file.length(), detectFileType(file.getName()));
    }

    public static List<String> getImageExtensions() {
        return List.of("png", "jpg", "jpeg");
    }

    private static String detectFileType(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot == -1 ? "unknown" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean detectBlackAndWhite(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_BYTE_GRAY || image.getType() == BufferedImage.TYPE_BYTE_BINARY) {
            return true;
        }

        int w = image.getWidth();
        int h = image.getHeight();
        int[] argbPixels = image.getRGB(0, 0, w, h, null, 0, w);

        int allowedColorful = (int) (argbPixels.length * COLORFUL_PIXEL_RATIO);
        int colorfulPixels = 0;

        for (int argb : argbPixels) {
            if (((argb >>> 24) & 0xFF) == 0) continue;

            int r = (argb >> 16) & 0xFF;
            int g = (argb >> 8) & 0xFF;
            int b = argb & 0xFF;

            int maxDiff = Math.max(Math.abs(r - g), Math.max(Math.abs(g - b), Math.abs(r - b)));
            if (maxDiff > CHANNEL_THRESHOLD && ++colorfulPixels > allowedColorful) {
                return false;
            }
        }
        return true;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public BufferedImage getImage() {
        return image;
    }

    public long getSize() {
        return size;
    }

    public String getFileType() {
        return fileType;
    }

    public String getResolution() {
        return resolution;
    }

    public boolean isBlackAndWhite() {
        return blackAndWhite;
    }
}