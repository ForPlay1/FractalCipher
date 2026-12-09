package fractalcipher.utils;

import fractalcipher.config.CipherMode;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.File;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class FileConflictResolver {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    public record ConflictChoice(boolean replace, boolean applyToAll) {}

    public static Set<File> resolve(File selectedFile, File outputDir, CipherMode mode, Stage ownerStage) {
        if (outputDir == null || selectedFile == null) {
            return Collections.emptySet();
        }

        List<File> sources = collectSourceFiles(selectedFile, mode);
        List<File> conflicts = new ArrayList<>();
        Map<File, File> targetMap = new HashMap<>();

        for (File src : sources) {
            File target = new File(outputDir, computeTargetName(mode, src));
            if (target.exists()) {
                conflicts.add(src);
                targetMap.put(src, target);
            }
        }

        if (conflicts.isEmpty()) {
            return Collections.emptySet();
        }

        Set<File> toSkip = new HashSet<>();
        Boolean applyToAllReplace = null;

        for (int i = 0; i < conflicts.size(); i++) {
            File src = conflicts.get(i);
            if (applyToAllReplace != null) {
                if (!applyToAllReplace) toSkip.add(src);
                continue;
            }

            ConflictChoice choice = showReplaceDialog(src, targetMap.get(src), i + 1, conflicts.size(), ownerStage);
            if (choice == null) return null;

            if (!choice.replace()) toSkip.add(src);
            if (choice.applyToAll()) applyToAllReplace = choice.replace();
        }
        return toSkip;
    }

    private static List<File> collectSourceFiles(File selectedFile, CipherMode mode) {
        if (mode != CipherMode.BENCRYPT && mode != CipherMode.BENDECRYPT) {
            return List.of(selectedFile);
        }

        File[] files = selectedFile.listFiles(f -> f.isFile() && (
                mode == CipherMode.BENCRYPT
                        ? CipherUtils.isImageToEncrypt(f.getName())
                        : f.getName().endsWith(CipherUtils.ENCRYPTED_SUFFIX + ".png")
        ));
        return files != null ? Arrays.asList(files) : Collections.emptyList();
    }

    private static String computeTargetName(CipherMode mode, File src) {
        boolean decryptMode = (mode == CipherMode.DECRYPT || mode == CipherMode.BENDECRYPT);
        return decryptMode
                ? CipherUtils.baseName(src.getName()).replace(CipherUtils.ENCRYPTED_SUFFIX, "") + "_decrypted.png"
                : CipherUtils.safeStem(src.getName()) + CipherUtils.ENCRYPTED_SUFFIX + ".png";
    }

    private static ConflictChoice showReplaceDialog(File source, File target, int index, int total, Stage ownerStage) {
        Dialog<ConflictChoice> dialog = new Dialog<>();
        dialog.initOwner(ownerStage);
        dialog.setTitle("Файл уже существует");
        dialog.setHeaderText(null);

        Label icon = new Label("⚠");
        icon.setStyle("-fx-font-size: 36px; -fx-text-fill: #f0a500; -fx-padding: 0 10 0 0;");
        dialog.getDialogPane().setGraphic(icon);

        ButtonType btnReplace = new ButtonType("Заменить", ButtonBar.ButtonData.YES);
        ButtonType btnSkip = new ButtonType("Пропустить", ButtonBar.ButtonData.NO);
        ButtonType btnCancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(btnReplace, btnSkip, btnCancel);

        Label header = new Label("В этой папке уже есть файл \"" + target.getName() + "\".");
        header.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        Label existInfo = createFileInfoLabel(target);
        Label newInfo = createFileInfoLabel(source);

        CheckBox applyToAll = new CheckBox();
        if (total <= 1) {
            applyToAll.setVisible(false);
            applyToAll.setManaged(false);
        } else {
            applyToAll.setText("Применить ко всем оставшимся (" + (total - index) + " из " + total + ")");
        }

        VBox content = new VBox(8,
                header, new Separator(),
                new Label("Существующий файл:"), existInfo, new Separator(),
                new Label("Исходный файл:"), newInfo, new Separator(),
                applyToAll
        );
        content.setPadding(new Insets(10));
        content.setPrefWidth(560);
        dialog.getDialogPane().setContent(content);

        dialog.setResultConverter(bt -> {
            if (bt == null || bt == btnCancel) return null;
            return new ConflictChoice(bt == btnReplace, applyToAll.isSelected());
        });
        return dialog.showAndWait().orElse(null);
    }

    private static Label createFileInfoLabel(File file) {
        String text = String.format("  %s   %s%n  %s",
                formatSize(file.length()),
                DATE_FMT.format(Instant.ofEpochMilli(file.lastModified())),
                file.getAbsolutePath());
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 12px; -fx-text-fill: #555;");
        return label;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return String.format("%.1f КБ", bytes / 1024.0);
        return String.format("%.1f МБ", bytes / (1024.0 * 1024.0));
    }
}
