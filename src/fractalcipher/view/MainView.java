package fractalcipher.view;

import fractalcipher.config.CipherMode;
import fractalcipher.config.DiffusionMode;
import fractalcipher.config.PermutationMode;
import fractalcipher.domain.EncryptionMode;
import fractalcipher.controller.CipherController;
import fractalcipher.model.CipherTask;
import fractalcipher.network.NetworkTransferManager;
import fractalcipher.utils.AppLogger;
import fractalcipher.utils.CipherUtils;
import fractalcipher.utils.FileConflictResolver;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class MainView {

    private final CipherController controller;
    private Consumer<CipherTask> onAction;

    private final BorderPane root = new BorderPane();
    private final Node mainScreenNode;
    private final AdvancedCipherPane advancedPane;
    private final PreviewPane previewPane;

    private File selectedFile;
    private File outputDir;
    private boolean modeChosen = false;
    private boolean inputChosen = false;
    private boolean outputChosen = false;
    private boolean isTransferring = false;

    private final ToggleGroup modeGroup = new ToggleGroup();
    private final ToggleGroup presetGroup = new ToggleGroup();

    private ToggleButton benchmarkBtn;
    private Button advancedBtn;
    private Button backBtn;

    private PermutationMode currentPerm;
    private DiffusionMode currentDiff;
    private EncryptionMode currentEncryptionMode = EncryptionMode.FULL;
    private Label customCipherLabel;

    private final Label fileLabel = new Label("Файл не выбран");
    private final Label outputLabel = new Label("Папка результата не выбрана");
    private final List<String> imageExtensions = fractalcipher.domain.Image.getImageExtensions();

    private Button runButton;
    private HBox transferStatusBox;
    private Label transferStatusLabel;

    private Label dropHint;
    private Button chooseButton;
    private VBox dropZoneBox;

    private Label outputHint;
    private Button chooseOutputButton;
    private VBox outputZoneBox;

    private VBox networkBox;
    private VBox receiverPane;
    private VBox senderPane;
    private Label networkHintLabel;
    private ComboBox<String> ipAddressField;
    private Button findBtn;

    private record CipherPreset(String displayName, PermutationMode perm, DiffusionMode diff) {}

    private final List<CipherPreset> topPresets = List.of(
            new CipherPreset("1. Burning ship + Logistic", PermutationMode.BURNING_SHIP, DiffusionMode.LOGISTIC),
            new CipherPreset("2. Mandelbrot + Logistic", PermutationMode.MANDELBROT, DiffusionMode.LOGISTIC),
            new CipherPreset("3. Burning ship + Arnold", PermutationMode.BURNING_SHIP, DiffusionMode.ARNOLD),
            new CipherPreset("4. Julia + Logistic", PermutationMode.JULIA, DiffusionMode.LOGISTIC),
            new CipherPreset("5. Julia + Arnold", PermutationMode.JULIA, DiffusionMode.ARNOLD)
    );

    public MainView(CipherController controller) {
        this.controller = controller;
        fractalcipher.exception.ErrorHandler.setErrorListener(msg -> {
            setTransferBusy(false, null);
            AppDialogs.showError(msg);
        });

        this.previewPane = new PreviewPane(this::getStage, this::switchToAdvancedMode);
        this.advancedPane = new AdvancedCipherPane(this::onCustomCipherApplied, this::switchToMainScreen);
        this.advancedPane.getView().setVisible(false);

        this.mainScreenNode = buildMainScreen();
        root.setCenter(new StackPane(mainScreenNode, advancedPane.getView()));
        updateEnabledState();
    }

    public Parent getRoot() {
        return root;
    }

    public void setOnAction(Consumer<CipherTask> onAction) {
        this.onAction = onAction;
    }

    public void onOperationCompleted(File resultFile) {
        setTransferBusy(false, null);
        CipherMode mode = getSelectedMode();
        boolean isDecrypted = (mode == CipherMode.DECRYPT || mode == CipherMode.NETWORK_RECEIVE);
        previewPane.setResult(resultFile, isDecrypted);
    }

    public void onMessage(String message) {
        setTransferBusy(false, null);
        if (message != null && !message.isBlank()) {
            AppDialogs.showAlert(message);
        }
    }

    private void onCustomCipherApplied(PermutationMode perm, DiffusionMode diff, EncryptionMode mode) {
        this.currentPerm = perm;
        this.currentDiff = diff;
        this.currentEncryptionMode = (mode != null) ? mode : EncryptionMode.FULL;
        presetGroup.selectToggle(null);
        if (customCipherLabel != null) {
            customCipherLabel.setText("Свой шифр: "
                    + formatCipherName(currentPerm, currentDiff, currentEncryptionMode)
                    + " [" + formatEncryptionMode(currentEncryptionMode) + "]");
            customCipherLabel.setVisible(true);
            customCipherLabel.setManaged(true);
        }
        updateEnabledState();
        switchToMainScreen();
    }

    private static String formatCipherName(PermutationMode perm, DiffusionMode diff, EncryptionMode mode) {
        return switch (mode) {
            case PERMUTATION_ONLY -> formatPermName(perm);
            case DIFFUSION_ONLY -> formatDiffName(diff);
            case FULL -> formatPermName(perm) + " + " + formatDiffName(diff);
        };
    }

    private static String formatPermName(PermutationMode perm) {
        return switch (perm) {
            case MANDELBROT -> "Мандельброт";
            case JULIA -> "Жюлиа";
            case CANTOR -> "Кантор";
            case BURNING_SHIP -> "Горящий корабль";
            case SIERPINSKI -> "Серпинский";
            case DRAGON -> "Дракон";
        };
    }

    private static String formatDiffName(DiffusionMode diff) {
        return switch (diff) {
            case LOGISTIC -> "Логистическая";
            case HENON -> "Хенон";
            case TENT -> "Тент";
            case LORENZ -> "Лоренц";
            case ROSSLER -> "Рёсслер";
            case ARNOLD -> "Арнольд";
        };
    }

    private static String formatEncryptionMode(EncryptionMode mode) {
        return switch (mode) {
            case PERMUTATION_ONLY -> "только перестановка";
            case DIFFUSION_ONLY -> "только диффузия";
            case FULL -> "полная схема";
        };
    }

    private void onModeSelected(CipherMode mode) {
        modeChosen = true;
        inputChosen = false;
        outputChosen = false;
        selectedFile = null;
        outputDir = null;
        setTransferBusy(false, null);

        fileLabel.setText(isFolderMode() ? "Папка не выбрана" : "Файл не выбран");
        fileLabel.setStyle("-fx-text-fill: #bbb;");
        outputLabel.setText("Папка результата не выбрана");
        outputLabel.setStyle("-fx-text-fill: #bbb;");
        previewPane.clear();

        boolean isSender = (mode == CipherMode.NETWORK_SEND);
        boolean isReceiver = (mode == CipherMode.NETWORK_RECEIVE);

        if (networkBox != null) {
            networkBox.setVisible(isSender || isReceiver);
            networkBox.setManaged(isSender || isReceiver);
            receiverPane.setVisible(isReceiver);
            receiverPane.setManaged(isReceiver);
            senderPane.setVisible(isSender);
            senderPane.setManaged(isSender);
        }

        if (isSender) {
            triggerDeviceDiscovery(false);
        }

        updateEnabledState();
    }

    private CipherMode getSelectedMode() {
        return (modeGroup.getSelectedToggle() instanceof ToggleButton btn) ? (CipherMode) btn.getUserData() : null;
    }

    private boolean isFolderMode() {
        CipherMode m = getSelectedMode();
        return m == CipherMode.BENCRYPT || m == CipherMode.BENDECRYPT;
    }

    private void switchToAdvancedScreen() {
        advancedPane.setSelection(currentPerm, currentDiff, currentEncryptionMode);
        advancedPane.getView().setVisible(true);
        mainScreenNode.setVisible(false);
    }

    private void switchToMainScreen() {
        mainScreenNode.setVisible(true);
        advancedPane.getView().setVisible(false);
    }

    private void switchToAdvancedMode() {
        backBtn.setVisible(true);
        backBtn.setManaged(true);
        benchmarkBtn.setVisible(true);
        benchmarkBtn.setManaged(true);
        advancedBtn.setVisible(true);
        advancedBtn.setManaged(true);
        updateEnabledState();
    }

    private void switchToNormalMode() {
        if (getSelectedMode() == CipherMode.BENCHMARK) {
            modeGroup.selectToggle(null);
            modeChosen = false;
            inputChosen = false;
            outputChosen = false;
            selectedFile = null;
            outputDir = null;
            fileLabel.setText("Файл не выбран");
            outputLabel.setText("Папка результата не выбрана");
            previewPane.clear();
        }
        backBtn.setVisible(false);
        backBtn.setManaged(false);
        benchmarkBtn.setVisible(false);
        benchmarkBtn.setManaged(false);
        advancedBtn.setVisible(false);
        advancedBtn.setManaged(false);
        updateEnabledState();
    }

    private Node buildMainScreen() {
        BorderPane mainPane = new BorderPane();
        mainPane.setLeft(buildSidebar());
        mainPane.setCenter(previewPane.getView());
        return mainPane;
    }

    private Node buildSidebar() {
        VBox sidebar = new VBox(12);
        sidebar.setPadding(new Insets(12));
        sidebar.setPrefWidth(320);
        sidebar.setStyle("-fx-background-color: #2b2b2b;");

        backBtn = new Button("← Вернуться в обычный режим");
        backBtn.setMaxWidth(Double.MAX_VALUE);
        backBtn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        backBtn.setOnAction(e -> switchToNormalMode());
        backBtn.setVisible(false);
        backBtn.setManaged(false);

        sidebar.getChildren().addAll(
                backBtn,
                buildDropZone(), fileLabel,
                new Separator(),
                section("Режим", buildModeButtons()),
                buildNetworkSection(),
                buildPresetSection(),
                new Separator(),
                buildOutputZone(), outputLabel,
                new Separator(),
                buildRunSection()
        );

        ScrollPane scroll = new ScrollPane(sidebar);
        scroll.setFitToWidth(true);
        scroll.setPrefWidth(340);
        scroll.setStyle("-fx-background: #2b2b2b;");
        return scroll;
    }

    private Node section(String title, Node content) {
        Label lbl = new Label(title);
        lbl.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        return new VBox(6, lbl, content);
    }

    private Node buildPresetSection() {
        Label lbl = new Label("Готовый шифр");
        lbl.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        Button infoBtn = createSmallInfoButton("Справка: какой шифр для чего лучше подходит",
                () -> AppDialogs.showPresetsInfo(getStage()));
        HBox header = new HBox(6, lbl, infoBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        return new VBox(6, header, buildPresetButtons());
    }

    private Node buildNetworkSection() {
        Label lbl = new Label("Обмен по сети");
        lbl.setStyle("-fx-text-fill: white; -fx-font-weight: bold;");
        Button infoBtn = createSmallInfoButton("Как передать файл на другой компьютер",
                () -> AppDialogs.showNetworkHelp(getStage()));
        HBox header = new HBox(6, lbl, infoBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        return new VBox(6, header, buildNetworkButtons());
    }

    private Button createSmallInfoButton(String tooltipText, Runnable onClick) {
        Button btn = new Button("?");
        btn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-size: 10px; " +
                "-fx-font-weight: bold; -fx-min-width: 17px; -fx-min-height: 17px; -fx-padding: 0; " +
                "-fx-background-radius: 9; -fx-cursor: hand;");
        btn.setTooltip(new Tooltip(tooltipText));
        btn.setOnAction(e -> onClick.run());
        return btn;
    }

    private Node buildModeButtons() {
        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(6);

        addModeToggle(grid, "Шифрование", CipherMode.ENCRYPT, 0, 0);
        addModeToggle(grid, "Расшифровка", CipherMode.DECRYPT, 1, 0);
        addModeToggle(grid, "Шифр. папки", CipherMode.BENCRYPT, 0, 1);
        addModeToggle(grid, "Расшиф. папки", CipherMode.BENDECRYPT, 1, 1);
        benchmarkBtn = addModeToggle(grid, "Бенчмарк", CipherMode.BENCHMARK, 0, 2);
        benchmarkBtn.setVisible(false);
        benchmarkBtn.setManaged(false);

        modeGroup.selectToggle(null);
        modeChosen = false;
        return grid;
    }

    private Node buildNetworkButtons() {
        VBox container = new VBox(8);
        GridPane grid = new GridPane();
        grid.setHgap(6);
        grid.setVgap(6);

        ToggleButton sendBtn = addModeToggle(grid, "Отправить", CipherMode.NETWORK_SEND, 0, 0);
        ToggleButton recvBtn = addModeToggle(grid, "Получить", CipherMode.NETWORK_RECEIVE, 1, 0);
        sendBtn.setTooltip(new Tooltip("Зашифровать картинку и отправить на другой ПК"));
        recvBtn.setTooltip(new Tooltip("Принять картинку от другого ПК по локальной сети"));

        networkBox = new VBox(8);
        networkBox.setVisible(false);
        networkBox.setManaged(false);
        networkBox.setPadding(new Insets(8));
        networkBox.setStyle("-fx-background-color: #343434; -fx-background-radius: 6; " +
                "-fx-border-color: #4a4a4a; -fx-border-radius: 6;");

        // --- Панель получателя ---
        receiverPane = new VBox(6);
        String localIp = CipherUtils.getLocalIpAddress();
        Label ipCaption = new Label("Ваш IP для отправителя:");
        ipCaption.setStyle("-fx-text-fill: #bbb; -fx-font-size: 11px;");
        Label ipValueLabel = new Label(localIp);
        ipValueLabel.setStyle("-fx-text-fill: #4caf50; -fx-font-weight: bold; -fx-font-size: 13px;");
        Button copyIpBtn = new Button("Копировать");
        copyIpBtn.setStyle("-fx-background-color: #444; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
        copyIpBtn.setOnAction(e -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(localIp);
            Clipboard.getSystemClipboard().setContent(content);
            copyIpBtn.setText("Скопировано ✓");
            PauseTransition pause = new PauseTransition(Duration.seconds(2));
            pause.setOnFinished(ev -> copyIpBtn.setText("Копировать"));
            pause.play();
        });
        HBox ipRow = new HBox(8, ipValueLabel, copyIpBtn);
        ipRow.setAlignment(Pos.CENTER_LEFT);
        Label recvSteps = new Label("1. Укажите папку сохранения ниже.\n2. Нажмите «Ожидать файл».\n3. Сообщите свой IP отправителю.");
        recvSteps.setStyle("-fx-text-fill: #ccc; -fx-font-size: 11px;");
        recvSteps.setWrapText(true);
        receiverPane.getChildren().addAll(ipCaption, ipRow, recvSteps);
        receiverPane.setVisible(false);
        receiverPane.setManaged(false);

        // --- Панель отправителя ---
        senderPane = new VBox(6);
        Label targetCaption = new Label("IP получателя в локальной сети:");
        targetCaption.setStyle("-fx-text-fill: #bbb; -fx-font-size: 11px;");
        ipAddressField = new ComboBox<>();
        ipAddressField.setPromptText("Например: 192.168.1.15");
        ipAddressField.setMaxWidth(Double.MAX_VALUE);
        ipAddressField.setEditable(true);
        ipAddressField.setStyle("-fx-background-color: #2b2b2b; -fx-text-fill: white;");
        ipAddressField.getEditor().textProperty().addListener((obs, oldV, newV) -> updateEnabledState());
        ipAddressField.valueProperty().addListener((obs, oldV, newV) -> updateEnabledState());
        HBox.setHgrow(ipAddressField, Priority.ALWAYS);

        findBtn = new Button("Найти");
        findBtn.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
        findBtn.setTooltip(new Tooltip("Автоматически найти открытые приёмники в локальной сети"));
        findBtn.setOnAction(e -> triggerDeviceDiscovery(true));

        HBox clientIpRow = new HBox(6, ipAddressField, findBtn);
        clientIpRow.setAlignment(Pos.CENTER_LEFT);

        networkHintLabel = new Label("Получатель должен заранее нажать «Получить» → «Ожидать файл».");
        networkHintLabel.setStyle("-fx-text-fill: #aaa; -fx-font-size: 11px;");
        networkHintLabel.setWrapText(true);

        senderPane.getChildren().addAll(targetCaption, clientIpRow, networkHintLabel);
        senderPane.setVisible(false);
        senderPane.setManaged(false);

        networkBox.getChildren().addAll(receiverPane, senderPane);
        container.getChildren().addAll(grid, networkBox);
        return container;
    }

    private void triggerDeviceDiscovery(boolean manualClick) {
        if (findBtn == null) return;
        findBtn.setDisable(true);
        findBtn.setText("Поиск...");
        networkHintLabel.setText("Ищем устройства с открытым приёмом в сети...");
        networkHintLabel.setStyle("-fx-text-fill: #9ad; -fx-font-size: 11px;");

        Thread searchThread = new Thread(() -> {
            List<String> found;
            try {
                found = controller.discoverNetworkDevices();
            } catch (Throwable t) {
                found = List.of();
                try {
                    AppLogger.error("Ошибка поиска устройств", t);
                } catch (Throwable ignored) {
                    t.printStackTrace();
                }
            }

            final List<String> result = found;
            Platform.runLater(() -> {
                findBtn.setDisable(false);
                findBtn.setText("Найти");
                ipAddressField.getItems().setAll(result);

                if (result.isEmpty()) {
                    networkHintLabel.setText("Никого не найдено. Убедитесь, что получатель нажал «Ожидать файл», или введите IP вручную.");
                    networkHintLabel.setStyle("-fx-text-fill: #f0a500; -fx-font-size: 11px;");
                    if (manualClick) {
                        AppDialogs.showAlert("Активные получатели в локальной сети не найдены.\n\nПопросите получателя нажать «Получить» → «Ожидать файл» или введите его IP вручную.");
                    }
                } else {
                    networkHintLabel.setText("Найдено устройств: " + result.size() + ". Выберите IP из списка.");
                    networkHintLabel.setStyle("-fx-text-fill: #4caf50; -fx-font-size: 11px;");
                    if (result.size() == 1 && getEnteredIp().isEmpty()) {
                        ipAddressField.setValue(result.get(0));
                    } else if (manualClick) {
                        ipAddressField.show();
                    }
                }
                updateEnabledState();
            });
        }, "network-discovery");
        searchThread.setDaemon(true);
        searchThread.start();
    }

    private String getEnteredIp() {
        if (ipAddressField == null) return "";
        String editorText = ipAddressField.getEditor() != null ? ipAddressField.getEditor().getText().trim() : "";
        if (!editorText.isEmpty()) return editorText;
        String value = ipAddressField.getValue();
        return value != null ? value.trim() : "";
    }

    private ToggleButton addModeToggle(GridPane grid, String text, CipherMode mode, int col, int row) {
        ToggleButton btn = new ToggleButton(text);
        btn.setToggleGroup(modeGroup);
        btn.setUserData(mode);
        btn.setPrefWidth(140);
        btn.setStyle("-fx-text-fill: white; -fx-background-color: #444; -fx-cursor: hand;");
        btn.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (btn.isSelected()) event.consume();
        });
        btn.selectedProperty().addListener((obs, was, is) -> {
            if (is) {
                btn.setStyle("-fx-text-fill: white; -fx-background-color: #0078d4;");
                onModeSelected(mode);
            } else {
                btn.setStyle("-fx-text-fill: white; -fx-background-color: #444;");
            }
        });
        grid.add(btn, col, row);
        return btn;
    }

    private Node buildPresetButtons() {
        VBox vbox = new VBox(6);
        for (CipherPreset preset : topPresets) {
            ToggleButton btn = new ToggleButton(preset.displayName());
            btn.setToggleGroup(presetGroup);
            btn.setUserData(preset);
            btn.setMaxWidth(Double.MAX_VALUE);
            btn.setStyle("-fx-text-fill: white; -fx-background-color: #444; -fx-alignment: CENTER_LEFT; -fx-cursor: hand;");
            btn.selectedProperty().addListener((obs, was, is) -> {
                if (is) {
                    currentPerm = preset.perm();
                    currentDiff = preset.diff();
                    currentEncryptionMode = EncryptionMode.FULL;
                    if (customCipherLabel != null) {
                        customCipherLabel.setVisible(false);
                        customCipherLabel.setManaged(false);
                    }
                    btn.setStyle("-fx-text-fill: white; -fx-background-color: #0078d4; -fx-alignment: CENTER_LEFT;");
                } else {
                    btn.setStyle("-fx-text-fill: white; -fx-background-color: #444; -fx-alignment: CENTER_LEFT;");
                }
                updateEnabledState();
            });
            vbox.getChildren().add(btn);
        }

        customCipherLabel = new Label("Выбран свой шифр (см. настройки)");
        customCipherLabel.setStyle("-fx-text-fill: #f0a500; -fx-font-size: 11px; -fx-wrap-text: true;");
        customCipherLabel.setVisible(false);
        customCipherLabel.setManaged(false);
        vbox.getChildren().add(customCipherLabel);

        advancedBtn = new Button("Расширенные настройки...");
        advancedBtn.setMaxWidth(Double.MAX_VALUE);
        advancedBtn.setStyle("-fx-background-color: #3a3a3a; -fx-text-fill: #ccc; -fx-cursor: hand;");
        advancedBtn.setOnAction(e -> switchToAdvancedScreen());
        advancedBtn.setVisible(false);
        advancedBtn.setManaged(false);
        vbox.getChildren().add(advancedBtn);
        return vbox;
    }

    private Node buildDropZone() {
        dropZoneBox = new VBox(8);
        dropZoneBox.setAlignment(Pos.CENTER);
        dropZoneBox.setPrefHeight(110);
        dropZoneBox.setStyle("-fx-border-color: #888; -fx-border-style: dashed; -fx-border-width: 2; " +
                "-fx-border-radius: 8; -fx-background-color: #3a3a3a; -fx-background-radius: 8;");

        dropHint = new Label("Сначала выберите режим");
        dropHint.setStyle("-fx-text-fill: #ddd; -fx-text-alignment: center;");
        dropHint.setWrapText(true);

        chooseButton = new Button("Выбрать входной файл/папку");
        chooseButton.setDisable(true);
        chooseButton.setOnAction(e -> onChooseInput());

        dropZoneBox.getChildren().addAll(dropHint, chooseButton);

        dropZoneBox.setOnDragOver(event -> {
            if (!modeChosen || getSelectedMode() == CipherMode.NETWORK_RECEIVE) {
                event.consume();
                return;
            }
            if (event.getDragboard().hasFiles()) event.acceptTransferModes(TransferMode.COPY);
            event.consume();
        });

        dropZoneBox.setOnDragDropped(event -> {
            if (!modeChosen || getSelectedMode() == CipherMode.NETWORK_RECEIVE) {
                event.setDropCompleted(false);
                event.consume();
                return;
            }
            Dragboard db = event.getDragboard();
            if (db.hasFiles()) {
                File f = db.getFiles().get(0);
                CipherMode mode = getSelectedMode();
                if (mode == CipherMode.BENCHMARK) {
                    if (f.isDirectory()) onFolderSelected(f);
                    else if (f.isFile()) onFileSelected(f);
                } else if (isFolderMode()) {
                    if (f.isDirectory()) onFolderSelected(f);
                    else AppDialogs.showAlert("В этом режиме нужно перетащить папку");
                } else {
                    if (f.isFile()) onFileSelected(f);
                    else AppDialogs.showAlert("Перетащите файл, а не папку");
                }
                event.setDropCompleted(true);
            } else {
                event.setDropCompleted(false);
            }
            event.consume();
        });
        return dropZoneBox;
    }

    private Node buildOutputZone() {
        outputZoneBox = new VBox(8);
        outputZoneBox.setAlignment(Pos.CENTER);
        outputZoneBox.setPrefHeight(95);
        outputZoneBox.setStyle("-fx-border-color: #888; -fx-border-style: dashed; -fx-border-width: 2; " +
                "-fx-border-radius: 8; -fx-background-color: #3a3a3a; -fx-background-radius: 8;");

        outputHint = new Label("Сначала выберите входной файл/папку");
        outputHint.setStyle("-fx-text-fill: #ddd; -fx-text-alignment: center;");
        outputHint.setWrapText(true);

        chooseOutputButton = new Button("Выбрать папку результата");
        chooseOutputButton.setDisable(true);
        chooseOutputButton.setOnAction(e -> onChooseOutput());

        outputZoneBox.getChildren().addAll(outputHint, chooseOutputButton);

        outputZoneBox.setOnDragOver(event -> {
            CipherMode m = getSelectedMode();
            boolean canDrop = modeChosen && (inputChosen || m == CipherMode.NETWORK_RECEIVE);
            if (!canDrop) {
                event.consume();
                return;
            }
            if (event.getDragboard().hasFiles()) event.acceptTransferModes(TransferMode.COPY);
            event.consume();
        });

        outputZoneBox.setOnDragDropped(event -> {
            CipherMode m = getSelectedMode();
            boolean canDrop = modeChosen && (inputChosen || m == CipherMode.NETWORK_RECEIVE);
            if (!canDrop) {
                event.setDropCompleted(false);
                event.consume();
                return;
            }
            Dragboard db = event.getDragboard();
            if (db.hasFiles()) {
                File f = db.getFiles().get(0);
                if (f.isDirectory()) onOutputSelected(f);
                else AppDialogs.showAlert("Для результата нужно перетащить папку");
                event.setDropCompleted(true);
            } else {
                event.setDropCompleted(false);
            }
            event.consume();
        });
        return outputZoneBox;
    }

    private Node buildRunSection() {
        runButton = new Button("Запустить");
        runButton.setPrefWidth(Double.MAX_VALUE);
        runButton.setPrefHeight(36);
        runButton.setStyle("-fx-background-color: #0078d4; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        runButton.setDisable(true);
        runButton.setOnAction(e -> onRun());

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(18, 18);
        transferStatusLabel = new Label("Ожидание...");
        transferStatusLabel.setStyle("-fx-text-fill: #9ad; -fx-font-size: 11px;");
        transferStatusLabel.setWrapText(true);
        transferStatusBox = new HBox(8, spinner, transferStatusLabel);
        transferStatusBox.setAlignment(Pos.CENTER_LEFT);
        transferStatusBox.setVisible(false);
        transferStatusBox.setManaged(false);
        return new VBox(8, runButton, transferStatusBox);
    }

    private void setTransferBusy(boolean busy, String statusText) {
        this.isTransferring = busy;
        if (transferStatusBox != null) {
            transferStatusBox.setVisible(busy);
            transferStatusBox.setManaged(busy);
            if (statusText != null) {
                transferStatusLabel.setText(statusText);
            }
        }
        updateEnabledState();
    }

    private void onChooseInput() {
        CipherMode mode = getSelectedMode();
        if (mode == null) {
            AppDialogs.showAlert("Сначала выберите режим работы.");
            return;
        }
        if (mode == CipherMode.NETWORK_RECEIVE) {
            AppDialogs.showAlert("В режиме «Получить» входной файл не нужен.");
            return;
        }
        if (mode == CipherMode.BENCHMARK) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Бенчмарк");
            alert.setHeaderText("Что вы хотите протестировать?");
            ButtonType btnFile = new ButtonType("Одно изображение");
            ButtonType btnFolder = new ButtonType("Папка с изображениями");
            ButtonType btnCancel = new ButtonType("Отмена", ButtonBar.ButtonData.CANCEL_CLOSE);
            alert.getButtonTypes().setAll(btnFile, btnFolder, btnCancel);
            alert.showAndWait().ifPresent(type -> {
                if (type == btnFile) onChooseFile();
                else if (type == btnFolder) onChooseFolder();
            });
        } else if (isFolderMode()) {
            onChooseFolder();
        } else {
            onChooseFile();
        }
    }

    private void onChooseFile() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Выберите изображение");
        String[] patterns = imageExtensions.stream().map(ext -> {
            String clean = ext.trim().toLowerCase();
            if (clean.startsWith(".")) return clean;
            if (clean.startsWith(".")) return "" + clean;
            return "*." + clean;
        }).toArray(String[]::new);
        if (patterns.length > 0) {
            FileChooser.ExtensionFilter imgFilter = new FileChooser.ExtensionFilter("Изображения", patterns);
            chooser.getExtensionFilters().add(imgFilter);
            chooser.setSelectedExtensionFilter(imgFilter);
        }
        File f = chooser.showOpenDialog(getStage());
        if (f != null) onFileSelected(f);
    }

    private void onChooseFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Выберите папку с изображениями");
        File dir = chooser.showDialog(getStage());
        if (dir != null) onFolderSelected(dir);
    }

    private void onChooseOutput() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Выберите папку для результата");
        File dir = chooser.showDialog(getStage());
        if (dir != null) onOutputSelected(dir);
    }

    private void onFileSelected(File file) {
        this.selectedFile = file;
        this.inputChosen = true;
        fileLabel.setText("Файл: " + file.getName());
        fileLabel.setStyle("-fx-text-fill: #9ad; -fx-wrap-text: true;");
        previewPane.setOriginal(file);
        updateEnabledState();
    }

    private void onFolderSelected(File dir) {
        this.selectedFile = dir;
        this.inputChosen = true;
        fileLabel.setText("Папка: " + dir.getName());
        fileLabel.setStyle("-fx-text-fill: #9ad; -fx-wrap-text: true;");
        previewPane.clear();
        updateEnabledState();
    }

    private void onOutputSelected(File dir) {
        this.outputDir = dir;
        this.outputChosen = true;
        outputLabel.setText("Результат: " + dir.getName());
        outputLabel.setStyle("-fx-text-fill: #9ad; -fx-wrap-text: true;");
        updateEnabledState();
    }

    private void onRun() {
        try {
            CipherMode mode = getSelectedMode();
            if (mode == null) {
                AppDialogs.showAlert("Ошибка: режим не распознан.");
                return;
            }

            boolean needOutput = (mode != CipherMode.BENCHMARK && mode != CipherMode.NETWORK_SEND);
            boolean needInput = (mode != CipherMode.NETWORK_RECEIVE);
            boolean needMethods = (mode == CipherMode.ENCRYPT || mode == CipherMode.BENCRYPT || mode == CipherMode.NETWORK_SEND);

            if (!modeChosen
                    || (needInput && (!inputChosen || selectedFile == null))
                    || (needOutput && (!outputChosen || outputDir == null))) {
                AppDialogs.showAlert("Выберите режим"
                        + (needInput ? " и входной файл/папку" : "")
                        + (needOutput ? " и папку результата" : ""));
                return;
            }

            if (needMethods && (currentPerm == null || currentDiff == null)) {
                AppDialogs.showAlert("Выберите готовый шифр или настройте свой в «Расширенных настройках».");
                return;
            }

            Set<File> skipFiles = Collections.emptySet();
            if (mode != CipherMode.BENCHMARK && mode != CipherMode.NETWORK_SEND && mode != CipherMode.NETWORK_RECEIVE) {
                Set<File> result = FileConflictResolver.resolve(selectedFile, outputDir, mode, getStage());
                if (result == null) return;
                skipFiles = result;
            }

            String ip = null;
            if (mode == CipherMode.NETWORK_SEND) {
                ip = getEnteredIp();
                if (ip.isEmpty()) {
                    AppDialogs.showAlert("Укажите IP-адрес получателя.\nНажмите «Найти» или введите IP вручную.");
                    return;
                }
            }

            if (mode == CipherMode.NETWORK_RECEIVE) {
                NetworkTransferManager.startDiscoveryListener();
                setTransferBusy(true, "Ожидаем подключение отправителя (IP: " + CipherUtils.getLocalIpAddress() + ")...");
            } else if (mode == CipherMode.NETWORK_SEND) {
                setTransferBusy(true, "Шифруем и отправляем на " + ip + "...");
            }

            if (onAction != null) {
                onAction.accept(new CipherTask(
                        mode,
                        currentPerm,
                        currentDiff,
                        selectedFile,
                        needOutput ? outputDir : null,
                        skipFiles,
                        ip,
                        currentEncryptionMode
                ));
            }
        } catch (Throwable t) {
            setTransferBusy(false, null);
            fractalcipher.exception.ErrorHandler.handle(t);
        }
    }

    private void updateEnabledState() {
        CipherMode mode = getSelectedMode();
        boolean needOutput = (mode != CipherMode.BENCHMARK && mode != CipherMode.NETWORK_SEND);
        boolean needInput = (mode != CipherMode.NETWORK_RECEIVE);
        boolean needMethods = (mode == CipherMode.ENCRYPT || mode == CipherMode.BENCRYPT || mode == CipherMode.NETWORK_SEND);

        for (Toggle t : presetGroup.getToggles()) {
            if (t instanceof ToggleButton btn) {
                btn.setDisable(!modeChosen || !needMethods || isTransferring);
                btn.setOpacity((!modeChosen || !needMethods) ? 0.4 : 1.0);
            }
        }

        if (dropZoneBox != null) {
            dropZoneBox.setVisible(needInput);
            dropZoneBox.setManaged(needInput);
            dropZoneBox.setDisable(!modeChosen || !needInput || isTransferring);
        }
        if (fileLabel != null) {
            fileLabel.setVisible(needInput);
            fileLabel.setManaged(needInput);
        }
        if (chooseButton != null) chooseButton.setDisable(!modeChosen || !needInput || isTransferring);

        if (outputZoneBox != null) {
            outputZoneBox.setVisible(needOutput);
            outputZoneBox.setManaged(needOutput);
            outputZoneBox.setDisable(!needOutput || !modeChosen || isTransferring);
        }
        if (chooseOutputButton != null) chooseOutputButton.setDisable(!needOutput || !modeChosen || isTransferring);
        if (outputLabel != null) {
            outputLabel.setVisible(needOutput);
            outputLabel.setManaged(needOutput);
        }

        if (dropHint != null) {
            if (!modeChosen) dropHint.setText("Сначала выберите режим");
            else if (mode == CipherMode.BENCHMARK) dropHint.setText("Перетащите файл ИЛИ папку сюда\nФорматы: " + String.join(", ", imageExtensions));
            else if (isFolderMode()) dropHint.setText("Перетащите папку с изображениями\nФорматы: " + String.join(", ", imageExtensions));
            else if (mode == CipherMode.NETWORK_SEND) dropHint.setText("Выберите картинку для отправки\nФорматы: " + String.join(", ", imageExtensions));
            else dropHint.setText("Перетащите файл сюда\nФорматы: " + String.join(", ", imageExtensions));
        }

        if (outputHint != null && needOutput) {
            if (!modeChosen) outputHint.setText("Сначала выберите режим");
            else if (mode == CipherMode.NETWORK_RECEIVE) outputHint.setText("Куда сохранить принятую картинку");
            else if (!inputChosen && needInput) outputHint.setText("Сначала выберите входной файл/папку");
            else outputHint.setText("Перетащите папку для результата сюда");
        }

        if (runButton != null) {
            if (mode == CipherMode.NETWORK_SEND) {
                runButton.setText("Зашифровать и отправить");
            } else if (mode == CipherMode.NETWORK_RECEIVE) {
                runButton.setText("Ожидать файл");
            } else {
                runButton.setText("Запустить");
            }

            boolean methodsChosen = !needMethods || (currentPerm != null && currentDiff != null);
            boolean outputIsReady = !needOutput || outputChosen;
            boolean inputIsReady = !needInput || (inputChosen && selectedFile != null);
            boolean ipIsReady = (mode != CipherMode.NETWORK_SEND) || !getEnteredIp().isEmpty();
            runButton.setDisable(isTransferring || !(modeChosen && inputIsReady && outputIsReady && methodsChosen && ipIsReady));
        }
    }

    public void onBenchmarkCompleted(List<fractalcipher.metrics.BenchmarkResult> results) {
        if (results != null && !results.isEmpty()) {
            BenchmarkResultsDialog.show(getStage(), results);
        }
    }

    private Stage getStage() {
        return (Stage) root.getScene().getWindow();
    }
}