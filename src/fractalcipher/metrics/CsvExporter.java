package fractalcipher.metrics;

import fractalcipher.config.AppSettings;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class CsvExporter {

    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private static final String HEADER =
            "ImageName,BlackAndWhite,Resolution,KeySeed,Permutation,Diffusion,"
                    + "TimeMs,Correlation,Entropy,NPCR,UACI,MSE";

    private CsvExporter() {}

    public static void export(List<BenchmarkResult> results, String baseFileName) throws IOException {
        Path dir = AppSettings.getCsvDir();
        Files.createDirectories(dir);

        String timestamp = LocalDateTime.now().format(FILE_TIMESTAMP);
        Path csvFile = dir.resolve(baseFileName + "_" + timestamp + ".csv");

        try (BufferedWriter writer = Files.newBufferedWriter(csvFile)) {
            writer.write(HEADER);
            writer.newLine();
            for (BenchmarkResult res : results) {
                writer.write(res.toCsvRow());
                writer.newLine();
            }
        }
    }
}
