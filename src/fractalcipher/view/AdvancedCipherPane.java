package fractalcipher.view;

import fractalcipher.config.DiffusionMode;
import fractalcipher.config.PermutationMode;
import fractalcipher.domain.EncryptionMode;
import fractalcipher.utils.HelpTexts;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

class AdvancedCipherPane {

    interface ApplyListener {
        void apply(PermutationMode perm, DiffusionMode diff, EncryptionMode mode);
    }

    private final BorderPane pane = new BorderPane();
    private final ToggleGroup permGroup = new ToggleGroup();
    private final ToggleGroup diffGroup = new ToggleGroup();
    private final ToggleGroup encModeGroup = new ToggleGroup();
    private final GridPane permutationGrid = new GridPane();
    private final GridPane diffusionGrid = new GridPane();

    private final ToggleButton permOnlyBtn = new ToggleButton("Только перестановка");
    private final ToggleButton diffOnlyBtn = new ToggleButton("Только диффузия");
    private final ToggleButton fullBtn = new ToggleButton("Полная схема");
    private final Label modeHint = new Label();

    AdvancedCipherPane(ApplyListener onApply, Runnable onCancel) {
        pane.setStyle("-fx-background-color: #1e1e1e;");

        HBox topBar = new HBox(15);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(15));
        topBar.setStyle("-fx-background-color: #252526; -fx-border-color: #3a3a3a; -fx-border-width: 0 0 1 0;");

        Button applyAndBackBtn = new Button("← Применить и вернуться");
        applyAndBackBtn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        applyAndBackBtn.setOnAction(e -> {
            EncryptionMode mode = getSelectedEncryptionMode();

            PermutationMode perm;
            DiffusionMode diff;

            if (mode == EncryptionMode.PERMUTATION_ONLY) {
                if (permGroup.getSelectedToggle() == null) {
                    AppDialogs.showAlert("Выберите источник перестановки.");
                    return;
                }
                perm = (PermutationMode) permGroup.getSelectedToggle().getUserData();
                // Диффузия не используется — передаём заглушку.
                // Внутри FractalChaosCipher с mode=PERMUTATION_ONLY источник диффузии
                // не вызывается, но CipherTask требует ненулевое значение.
                diff = DiffusionMode.LOGISTIC;
            } else if (mode == EncryptionMode.DIFFUSION_ONLY) {
                if (diffGroup.getSelectedToggle() == null) {
                    AppDialogs.showAlert("Выберите источник диффузии.");
                    return;
                }
                perm = PermutationMode.MANDELBROT;
                diff = (DiffusionMode) diffGroup.getSelectedToggle().getUserData();
            } else {
                if (permGroup.getSelectedToggle() == null) {
                    AppDialogs.showAlert("Выберите источник перестановки.");
                    return;
                }
                if (diffGroup.getSelectedToggle() == null) {
                    AppDialogs.showAlert("Выберите источник диффузии.");
                    return;
                }
                perm = (PermutationMode) permGroup.getSelectedToggle().getUserData();
                diff = (DiffusionMode) diffGroup.getSelectedToggle().getUserData();
            }

            onApply.apply(perm, diff, mode);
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

        Label modeLabel = new Label("Режим шифрования:");
        modeLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");

        setupModeButton(permOnlyBtn, EncryptionMode.PERMUTATION_ONLY,
                "Исследовательский режим: только перестановка. НЕ для реального шифрования.");
        setupModeButton(diffOnlyBtn, EncryptionMode.DIFFUSION_ONLY,
                "Исследовательский режим: только диффузия. НЕ для реального шифрования.");
        setupModeButton(fullBtn, EncryptionMode.FULL,
                "Полная схема: перестановка + диффузия + CBC с S-боксами. Рекомендуется.");

        modeHint.setWrapText(true);
        fullBtn.setSelected(true);

        HBox modeButtons = new HBox(10, permOnlyBtn, diffOnlyBtn, fullBtn);
        modeButtons.setAlignment(Pos.CENTER_LEFT);

        VBox modeBox = new VBox(6, modeLabel, modeButtons, modeHint);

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

        content.getChildren().addAll(
                permLabel, permutationGrid,
                diffLabel, diffusionGrid,
                modeBox,
                infoLabel, infoArea
        );

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: #1e1e1e;");
        pane.setCenter(scroll);
    }

    Node getView() {
        return pane;
    }

    void setSelection(PermutationMode perm, DiffusionMode diff, EncryptionMode mode) {
        if (mode == null) mode = EncryptionMode.FULL;

        if (mode == EncryptionMode.PERMUTATION_ONLY || mode == EncryptionMode.FULL) {
            selectToggle(permutationGrid, perm);
        }
        if (mode == EncryptionMode.DIFFUSION_ONLY || mode == EncryptionMode.FULL) {
            selectToggle(diffusionGrid, diff);
        }
        selectToggleMode(mode);
        updateModeBasedAvailability();
    }

    private void setupModeButton(ToggleButton btn, EncryptionMode mode, String tooltip) {
        btn.setToggleGroup(encModeGroup);
        btn.setUserData(mode);
        btn.setTooltip(new Tooltip(tooltip));
        btn.setStyle("-fx-text-fill: white; -fx-background-color: #444;");
        btn.selectedProperty().addListener((obs, was, is) -> {
            btn.setStyle(is
                    ? "-fx-text-fill: white; -fx-background-color: #0078d4;"
                    : "-fx-text-fill: white; -fx-background-color: #444;");
            if (is) {
                updateModeBasedAvailability();
            }
        });
    }

    private void updateModeBasedAvailability() {
        EncryptionMode mode = getSelectedEncryptionMode();
        boolean permOnly = (mode == EncryptionMode.PERMUTATION_ONLY);
        boolean diffOnly = (mode == EncryptionMode.DIFFUSION_ONLY);

        setGridDisabled(diffusionGrid, permOnly);
        setGridDisabled(permutationGrid, diffOnly);

        String description = switch (mode) {
            case PERMUTATION_ONLY -> "Только перестановка: пиксели меняются местами, значения не трогаются.";
            case DIFFUSION_ONLY -> "Только диффузия: значения пикселей меняются, порядок сохраняется.";
            case FULL -> "Перестановка + диффузия + CBC с S-боксами.";
        };

        if (mode == EncryptionMode.FULL) {
            modeHint.setText("✓ " + description + " Рекомендуется для реального шифрования.");
            modeHint.setStyle("-fx-text-fill: #4caf50; -fx-font-size: 12px; -fx-wrap-text: true;");
        } else {
            modeHint.setText("⚠ Только для исследований: " + description
                    + " НЕ используйте для защиты реальных данных.");
            modeHint.setStyle("-fx-text-fill: #f0a500; -fx-font-weight: bold; -fx-font-size: 12px; -fx-wrap-text: true;");
        }
    }

    private void setGridDisabled(GridPane grid, boolean disabled) {
        if (grid == null) return;
        grid.setDisable(disabled);
        grid.setOpacity(disabled ? 0.4 : 1.0);
    }

    private void selectDefaultToggle(GridPane grid) {
        for (Node node : grid.getChildren()) {
            if (node instanceof ToggleButton btn) {
                btn.setSelected(true);
                return;
            }
        }
    }

    private EncryptionMode getSelectedEncryptionMode() {
        if (encModeGroup.getSelectedToggle() instanceof ToggleButton btn
                && btn.getUserData() instanceof EncryptionMode m) {
            return m;
        }
        return EncryptionMode.FULL;
    }

    private void selectToggleMode(EncryptionMode mode) {
        if (mode == null) mode = EncryptionMode.FULL;
        for (Toggle t : encModeGroup.getToggles()) {
            if (t instanceof ToggleButton btn && btn.getUserData() == mode) {
                btn.setSelected(true);
                return;
            }
        }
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
                        : "-fx-text-fill: white; -fx-background-color: #444;"));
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