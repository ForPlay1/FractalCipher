package fractalcipher.view;

import fractalcipher.config.AppSettings;
import fractalcipher.utils.AppLogger;
import fractalcipher.utils.HelpTexts;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Path;

final class AppDialogs {

    private AppDialogs() {}

    static void showAlert(String message) {
        new Alert(Alert.AlertType.INFORMATION, message).showAndWait();
    }

    static void showSettingsDialog(Stage owner, Runnable onDevModeClicked) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Настройки");
        dialog.setHeaderText("Папки по умолчанию для сохранения результатов");

        ButtonType saveBtnType = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtnType = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(saveBtnType, cancelBtnType);

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(12);
        grid.setPadding(new Insets(14));

        TextField csvField = addPathRow(
                grid, 0, "Папка для CSV:", owner, "CSV",
                AppSettings.getCsvDir(), Path.of("benchmarks").toAbsolutePath().toString(), null
        );
        TextField keysField = addPathRow(
                grid, 1, "Папка для ключей:", owner, "Keys",
                AppSettings.getKeysDir(), "", "Рядом с зашифрованным файлом (по умолчанию)"
        );
        TextField logsField = addPathRow(
                grid, 2, "Папка для логов:", owner, "Logs",
                AppSettings.getLogsDir(), Path.of("logs").toAbsolutePath().toString(), null
        );

        Button devModeBtn = new Button("🛠 Расширенные возможности (Бенчмарк и все алгоритмы)");
        devModeBtn.setMaxWidth(Double.MAX_VALUE);
        devModeBtn.setStyle("-fx-text-fill: black; -fx-font-weight: bold; -fx-cursor: hand;");
        devModeBtn.setOnAction(e -> {
            dialog.close();
            if (onDevModeClicked != null) {
                onDevModeClicked.run();
            }
        });

        VBox contentBox = new VBox(15, grid, new Separator(), devModeBtn);
        contentBox.setPadding(new Insets(10, 0, 0, 0));
        dialog.getDialogPane().setContent(contentBox);

        dialog.showAndWait().ifPresent(bt -> {
            if (bt == saveBtnType) {
                Path oldLogsDir = AppSettings.getLogsDir().toAbsolutePath().normalize();

                AppSettings.setCsvDir((Path) csvField.getUserData());
                AppSettings.setKeysDir((Path) keysField.getUserData());
                AppSettings.setLogsDir((Path) logsField.getUserData());

                Path newLogsDir = AppSettings.getLogsDir().toAbsolutePath().normalize();
                if (!oldLogsDir.equals(newLogsDir)) {
                    AppLogger.reconfigure(newLogsDir);
                }
                AppLogger.info("Настройки папок обновлены.");
            }
        });
    }

    private static TextField addPathRow(GridPane grid, int row, String label, Stage owner,
                                        String chooserTitle, Path initialPath, String defaultText, String promptText) {
        TextField field = new TextField(initialPath != null ? initialPath.toAbsolutePath().toString() : "");
        field.setUserData(initialPath);
        field.setEditable(false);
        field.setPrefWidth(340);
        if (promptText != null) {
            field.setPromptText(promptText);
        }

        Button browseBtn = new Button("Обзор...");
        browseBtn.setOnAction(e -> {
            File dir = chooseDirectory(owner, chooserTitle, (Path) field.getUserData());
            if (dir != null) {
                Path selected = dir.toPath();
                field.setUserData(selected);
                field.setText(dir.getAbsolutePath());
            }
        });

        Button resetBtn = new Button("Сброс");
        resetBtn.setOnAction(e -> {
            field.setUserData(null);
            field.setText(defaultText);
        });

        grid.add(new Label(label), 0, row);
        grid.add(field, 1, row);
        grid.add(browseBtn, 2, row);
        grid.add(resetBtn, 3, row);
        return field;
    }

    static void showPresetsInfo(Stage owner) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(owner);
        alert.setTitle("Справка по готовым шифрам");
        alert.setHeaderText("Краткое руководство по выбору шифра");

        TextArea textArea = new TextArea(HelpTexts.getPresetsInfo());
        textArea.setEditable(false);
        textArea.setWrapText(true);
        textArea.setPrefWidth(520);
        textArea.setPrefHeight(350);
        textArea.setStyle("-fx-font-family: 'Segoe UI', sans-serif; -fx-font-size: 13px; -fx-control-inner-background: #f4f4f4; -fx-text-fill: #333;");

        alert.getDialogPane().setContent(textArea);
        alert.showAndWait();
    }

    private static File chooseDirectory(Stage owner, String title, Path initialPath) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(title);
        if (initialPath != null && initialPath.toFile().isDirectory()) {
            chooser.setInitialDirectory(initialPath.toFile());
        }
        return chooser.showDialog(owner);
    }
}
