package fractalcipher.view;

import fractalcipher.utils.AppLogger;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.io.File;
import java.util.function.Supplier;

class PreviewPane {

    private final BorderPane container = new BorderPane();
    private final ImageView preview = new ImageView();
    private final Label titleLabel = new Label("Предпросмотр");
    private final ToggleButton switchButton = new ToggleButton("Показать результат");

    private Image originalImage;
    private Image resultImage;
    private boolean showingResult = false;
    private boolean isDecryptedResult = false;

    PreviewPane(Supplier<Stage> stageSupplier, Runnable onEnableDevMode) {
        container.setStyle("-fx-background-color: #1e1e1e;");

        HBox topBar = new HBox(10);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(10, 14, 10, 14));
        topBar.setStyle("-fx-background-color: #252526; -fx-border-color: #3a3a3a; -fx-border-width: 0 0 1 0;");

        titleLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-weight: bold; -fx-font-size: 13px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        switchButton.setDisable(true);
        switchButton.setStyle("-fx-text-fill: white; -fx-background-color: #444; -fx-padding: 5 12;");
        switchButton.selectedProperty().addListener((obs, was, isSelected) -> {
            this.showingResult = isSelected;
            switchButton.setStyle(isSelected
                    ? "-fx-text-fill: white; -fx-background-color: #0078d4; -fx-padding: 5 12;"
                    : "-fx-text-fill: white; -fx-background-color: #444; -fx-padding: 5 12;");
            updateDisplay();
        });

        Button settingsButton = new Button("⚙");
        settingsButton.setTooltip(new Tooltip("Настройки папок по умолчанию"));
        settingsButton.setStyle("-fx-text-fill: white; -fx-background-color: #3a3a3a; -fx-font-size: 15px; -fx-padding: 3 10; -fx-cursor: hand;");
        settingsButton.setOnAction(e -> AppDialogs.showSettingsDialog(stageSupplier.get(), onEnableDevMode));

        topBar.getChildren().addAll(titleLabel, spacer, switchButton, settingsButton);
        container.setTop(topBar);

        StackPane imagePane = new StackPane(preview);
        imagePane.setStyle("-fx-background-color: #1e1e1e;");
        preview.setPreserveRatio(true);
        preview.fitWidthProperty().bind(imagePane.widthProperty().subtract(20));
        preview.fitHeightProperty().bind(imagePane.heightProperty().subtract(20));
        container.setCenter(imagePane);
    }

    Node getView() {
        return container;
    }

    void setOriginal(File file) {
        try {
            this.originalImage = new Image(file.toURI().toString());
            this.resultImage = null;
            this.showingResult = false;
            this.isDecryptedResult = false;
            switchButton.setSelected(false);
            updateDisplay();
        } catch (Exception ex) {
            clear();
        }
    }

    void setResult(File resultFile, boolean isDecrypted) {
        if (resultFile == null || !resultFile.exists()) return;
        try {
            this.resultImage = new Image(resultFile.toURI().toString());
            this.isDecryptedResult = isDecrypted;
            this.showingResult = true;
            switchButton.setSelected(true);
            updateDisplay();
        } catch (Exception ex) {
            try {
                AppLogger.error("Не удалось загрузить изображение для предпросмотра", ex);
            } catch (Throwable ignored) {
                ex.printStackTrace();
            }
        }
    }

    void clear() {
        this.originalImage = null;
        this.resultImage = null;
        this.showingResult = false;
        this.isDecryptedResult = false;
        switchButton.setSelected(false);
        updateDisplay();
    }

    private void updateDisplay() {
        boolean hasOriginal = (originalImage != null);
        boolean hasResult = (resultImage != null);

        if (!hasOriginal && !hasResult) {
            preview.setImage(null);
            titleLabel.setText("Предпросмотр");
            switchButton.setDisable(true);
            switchButton.setText("Показать результат");
            return;
        }

        switchButton.setDisable(!(hasOriginal && hasResult));
        if (showingResult && hasResult) {
            preview.setImage(resultImage);
            titleLabel.setText(isDecryptedResult
                    ? "Режим: Расшифрованное изображение"
                    : "Режим: Зашифрованное изображение");
            switchButton.setText("Показать исходное изображение");
        } else if (hasOriginal) {
            preview.setImage(originalImage);
            titleLabel.setText("Режим: Исходное изображение");
            switchButton.setText("Показать результат");
        }
    }
}