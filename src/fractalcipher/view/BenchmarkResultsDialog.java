package fractalcipher.view;

import fractalcipher.metrics.BenchmarkResult;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;
import java.util.Locale;

final class BenchmarkResultsDialog {

    private BenchmarkResultsDialog() {}

    static void show(Stage owner, List<BenchmarkResult> results) {
        Stage dialog = new Stage();
        if (owner != null) {
            dialog.initOwner(owner);
            dialog.initModality(Modality.WINDOW_MODAL);
        }
        dialog.setTitle("Результаты бенчмарка");

        Label title = new Label("Сводная таблица криптографических метрик");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");

        Label subtitle = new Label("Нажмите на заголовок любого столбца для сортировки. Всего прогонов: " + results.size());
        subtitle.setStyle("-fx-text-fill: #aaaaaa; -fx-font-size: 12px;");

        VBox headerBox = new VBox(4, title, subtitle);
        headerBox.setPadding(new Insets(14, 16, 12, 16));
        headerBox.setStyle("-fx-background-color: #252526; -fx-border-color: #3a3a3a; -fx-border-width: 0 0 1 0;");

        TableView<BenchmarkResult> table = buildTable(results);

        Label legend = new Label(
                "Ориентиры:  Время — меньше лучше  |  Корреляция — ближе к 0  |  " +
                        "Энтропия — ближе к 8.0  |  NPCR — > 99.6%  |  UACI — ≈ 33.4%  |  MSE — 0.0"
        );
        legend.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 11px;");
        legend.setWrapText(true);

        Button closeBtn = new Button("Закрыть");
        closeBtn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 6 18; -fx-cursor: hand;");
        closeBtn.setOnAction(e -> dialog.close());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox footer = new HBox(12, legend, spacer, closeBtn);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(10, 16, 10, 16));
        footer.setStyle("-fx-background-color: #252526; -fx-border-color: #3a3a3a; -fx-border-width: 1 0 0 0;");

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #1e1e1e;");
        root.setTop(headerBox);
        root.setCenter(table);
        root.setBottom(footer);

        Scene scene = new Scene(root, 1180, 620);
        dialog.setScene(scene);
        dialog.showAndWait();
    }

    private static TableView<BenchmarkResult> buildTable(List<BenchmarkResult> results) {
        TableView<BenchmarkResult> table = new TableView<>();
        table.setItems(FXCollections.observableArrayList(results));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<BenchmarkResult, String> imgCol = new TableColumn<>("Файл");
        imgCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().imageName));
        imgCol.setPrefWidth(140);

        TableColumn<BenchmarkResult, String> typeCol = new TableColumn<>("Тип");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().blackAndWhite ? "Ч/Б" : "RGB"));
        typeCol.setPrefWidth(55);

        TableColumn<BenchmarkResult, String> resCol = new TableColumn<>("Разрешение");
        resCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().resolution));
        resCol.setPrefWidth(95);

        TableColumn<BenchmarkResult, Number> seedCol = new TableColumn<>("Seed");
        seedCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().keySeed));
        seedCol.setPrefWidth(55);

        TableColumn<BenchmarkResult, String> permCol = new TableColumn<>("Перестановка");
        permCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().permutationName));
        permCol.setPrefWidth(120);

        TableColumn<BenchmarkResult, String> diffCol = new TableColumn<>("Диффузия");
        diffCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().diffusionName));
        diffCol.setPrefWidth(110);

        TableColumn<BenchmarkResult, Number> timeCol = new TableColumn<>("Время (мс)");
        timeCol.setCellValueFactory(c -> new SimpleLongProperty(c.getValue().encryptionTimeMs));
        timeCol.setPrefWidth(90);

        TableColumn<BenchmarkResult, Number> corrCol = formatDoubleCol("Корреляция", r -> r.correlation, "%.4f", 95);
        TableColumn<BenchmarkResult, Number> entCol = formatDoubleCol("Энтропия", r -> r.entropy, "%.4f", 85);
        TableColumn<BenchmarkResult, Number> npcrCol = formatDoubleCol("NPCR (%)", r -> r.npcr, "%.2f", 85);
        TableColumn<BenchmarkResult, Number> uaciCol = formatDoubleCol("UACI (%)", r -> r.uaci, "%.2f", 85);
        TableColumn<BenchmarkResult, Number> mseCol = formatDoubleCol("MSE", r -> r.mse, "%.4f", 75);

        table.getColumns().addAll(
                imgCol, typeCol, resCol, seedCol, permCol, diffCol,
                timeCol, corrCol, entCol, npcrCol, uaciCol, mseCol
        );
        return table;
    }

    private interface DoubleExtractor {
        double get(BenchmarkResult r);
    }

    private static TableColumn<BenchmarkResult, Number> formatDoubleCol(
            String title, DoubleExtractor extractor, String pattern, double width) {
        TableColumn<BenchmarkResult, Number> col = new TableColumn<>(title);
        col.setCellValueFactory(c -> new SimpleDoubleProperty(extractor.get(c.getValue())));
        col.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(Number item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.format(Locale.US, pattern, item.doubleValue()));
            }
        });
        col.setPrefWidth(width);
        return col;
    }
}
