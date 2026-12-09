package fractalcipher.view;

import fractalcipher.config.DiffusionMode;
import fractalcipher.config.PermutationMode;
import fractalcipher.utils.HelpTexts;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.function.BiConsumer;

class AdvancedCipherPane {

    private final BorderPane pane = new BorderPane();
    private final ToggleGroup permGroup = new ToggleGroup();
    private final ToggleGroup diffGroup = new ToggleGroup();
    private final GridPane permutationGrid = new GridPane();
    private final GridPane diffusionGrid = new GridPane();

    AdvancedCipherPane(BiConsumer<PermutationMode, DiffusionMode> onApply, Runnable onCancel) {
        pane.setStyle("-fx-background-color: #1e1e1e;");

        HBox topBar = new HBox(15);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(15));
        topBar.setStyle("-fx-background-color: #252526; -fx-border-color: #3a3a3a; -fx-border-width: 0 0 1 0;");

        Button applyAndBackBtn = new Button("← Применить и вернуться");
        applyAndBackBtn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        applyAndBackBtn.setOnAction(e -> {
            if (permGroup.getSelectedToggle() != null && diffGroup.getSelectedToggle() != null) {
                PermutationMode perm = (PermutationMode) permGroup.getSelectedToggle().getUserData();
                DiffusionMode diff = (DiffusionMode) diffGroup.getSelectedToggle().getUserData();
                onApply.accept(perm, diff);
            } else {
                AppDialogs.showAlert("Пожалуйста, выберите и перестановку, и диффузию.");
            }
        });

        Button cancelBtn = new Button("Отмена");
        cancelBtn.setStyle("-fx-background-color: #444; -fx-text-fill: white; -fx-cursor: hand;");
        cancelBtn.setOnAction(e -> onCancel.run());

        Label title = new Label("Расширенные настройки шифра");
        title.setStyle("-fx-text-fill: white; -fx-font-size: 16px; -fx-font-weight: bold;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        topBar.getChildren().addAll(title, spacer, cancelBtn, applyAndBackBtn);
        pane.setTop(topBar);

        buildGrids();

        VBox content = new VBox(20);
        content.setPadding(new Insets(30));
        content.setAlignment(Pos.TOP_LEFT);

        Label permLabel = new Label("Источник перестановки:");
        permLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
        Label diffLabel = new Label("Источник диффузии:");
        diffLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
        Label infoLabel = new Label("Справка по выбранному алгоритму:");
        infoLabel.setStyle("-fx-text-fill: #f0a500; -fx-font-weight: bold; -fx-padding: 10 0 0 0;");

        TextArea infoArea = new TextArea("Выберите фрактал и хаотическую карту, чтобы увидеть подробную справку об их скорости и надежности.");
        infoArea.setEditable(false);
        infoArea.setWrapText(true);
        infoArea.setPrefHeight(130);
        infoArea.setStyle("-fx-control-inner-background: #252526; -fx-text-fill: #e0e0e0; -fx-font-family: 'Segoe UI', sans-serif; -fx-font-size: 13px;");

        permGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT != null && newT.getUserData() instanceof PermutationMode p) {
                infoArea.setText(HelpTexts.getPermutationHelp(p));
            }
        });
        diffGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
            if (newT != null && newT.getUserData() instanceof DiffusionMode d) {
                infoArea.setText(HelpTexts.getDiffusionHelp(d));
            }
        });

        content.getChildren().addAll(permLabel, permutationGrid, diffLabel, diffusionGrid, infoLabel, infoArea);

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #1e1e1e;");
        pane.setCenter(scroll);
    }

    Node getView() {
        return pane;
    }

    void setSelection(PermutationMode perm, DiffusionMode diff) {
        selectToggle(permutationGrid, perm);
        selectToggle(diffusionGrid, diff);
    }

    private void buildGrids() {
        permutationGrid.setHgap(6);
        permutationGrid.setVgap(6);
        addToggle(permutationGrid, "Мандельброт", PermutationMode.MANDELBROT, permGroup, 0, 0);
        addToggle(permutationGrid, "Жюлиа", PermutationMode.JULIA, permGroup, 1, 0);
        addToggle(permutationGrid, "Кантор", PermutationMode.CANTOR, permGroup, 0, 1);
        addToggle(permutationGrid, "Горящий корабль", PermutationMode.BURNING_SHIP, permGroup, 1, 1);
        addToggle(permutationGrid, "Серпинский", PermutationMode.SIERPINSKI, permGroup, 0, 2);
        addToggle(permutationGrid, "Дракон", PermutationMode.DRAGON, permGroup, 1, 2);

        diffusionGrid.setHgap(6);
        diffusionGrid.setVgap(6);
        addToggle(diffusionGrid, "Логистическая", DiffusionMode.LOGISTIC, diffGroup, 0, 0);
        addToggle(diffusionGrid, "Хенон", DiffusionMode.HENON, diffGroup, 1, 0);
        addToggle(diffusionGrid, "Тент", DiffusionMode.TENT, diffGroup, 0, 1);
        addToggle(diffusionGrid, "Лоренц", DiffusionMode.LORENZ, diffGroup, 1, 1);
        addToggle(diffusionGrid, "Рёсслер", DiffusionMode.ROSSLER, diffGroup, 0, 2);
        addToggle(diffusionGrid, "Арнольд", DiffusionMode.ARNOLD, diffGroup, 1, 2);
    }

    private void addToggle(GridPane grid, String text, Enum<?> value, ToggleGroup group, int col, int row) {
        ToggleButton btn = new ToggleButton(text);
        btn.setToggleGroup(group);
        btn.setUserData(value);
        btn.setPrefWidth(140);
        btn.setStyle("-fx-text-fill: white; -fx-background-color: #444;");

        btn.selectedProperty().addListener((obs, was, is) ->
                btn.setStyle(is
                        ? "-fx-text-fill: white; -fx-background-color: #0078d4;"
                        : "-fx-text-fill: white; -fx-background-color: #444;")
        );
        grid.add(btn, col, row);
    }

    private void selectToggle(GridPane grid, Enum<?> value) {
        if (value == null) return;
        for (Node node : grid.getChildren()) {
            if (node instanceof ToggleButton btn && btn.getUserData() == value) {
                btn.setSelected(true);
                return;
            }
        }
    }
}
