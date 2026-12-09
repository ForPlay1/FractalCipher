package fractalcipher.controller;

import fractalcipher.config.*;
import fractalcipher.domain.*;
import fractalcipher.exception.ErrorHandler;
import fractalcipher.exception.InvalidInputException;
import fractalcipher.metrics.BenchmarkResult;
import fractalcipher.metrics.BenchmarkRunner;
import fractalcipher.metrics.CsvExporter;
import fractalcipher.model.CipherTask;
import fractalcipher.model.EncryptionKey;
import fractalcipher.model.KeyManager;
import fractalcipher.model.diffusion.DiffusionSourceFactory;
import fractalcipher.model.permutation.PermutationSourceFactory;
import fractalcipher.network.EcdhKeyExchange;
import fractalcipher.network.NetworkTransferManager;
import fractalcipher.utils.AppLogger;
import fractalcipher.utils.CipherUtils;
import fractalcipher.view.ConsoleView;
import fractalcipher.view.ImageView;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class CipherController {

    private static final int BENCHMARK_KEYS = 5;

    private final PermutationSourceFactory permutationFactory = new PermutationSourceFactory();
    private final DiffusionSourceFactory diffusionFactory = new DiffusionSourceFactory();
    private final ImageView view = new ConsoleView();

    private volatile Consumer<File> onResultReady;
    private volatile Consumer<String> onMessageReady;

    public void setOnResultReady(Consumer<File> listener) {
        this.onResultReady = listener;
    }

    public void setOnMessageReady(Consumer<String> listener) {
        this.onMessageReady = listener;
    }

    private void notifyUser(String message) {
        Consumer<String> listener = this.onMessageReady;
        if (listener != null) {
            listener.accept(message);
        } else {
            System.out.println("[Сообщение] " + message);
        }
    }

    public void processTask(CipherTask task) {
        if (task == null || task.mode() == null) {
            AppLogger.warning("Запуск отменен: не выбран режим.");
            return;
        }

        CipherMode mode = task.mode();
        File input = task.input();
        File output = task.outputDir();
        Set<File> skipFiles = task.skipFiles() != null ? task.skipFiles() : Collections.emptySet();

        if (mode != CipherMode.NETWORK_RECEIVE && input == null) {
            AppLogger.warning("Запуск отменен: не выбран входной файл.");
            return;
        }

        AppLogger.info("Запуск операции. Режим: " + mode.name());
        if (input != null) AppLogger.info("Вход: " + input.getAbsolutePath());
        if (output != null) AppLogger.info("Выход: " + output.getAbsolutePath());

        try {
            switch (mode) {
                case BENCRYPT -> runBatchEncrypt(task.perm().getName(), task.diff().getName(), input, output, skipFiles);
                case BENDECRYPT -> runBatchDecrypt(input, output, skipFiles);
                case BENCHMARK -> runBenchmark(input);
                case ENCRYPT, DECRYPT -> {
                    Image image = Image.loadFromFile(input.getName(), input.getName(), input);
                    runSingle(
                            mode,
                            task.perm() != null ? task.perm().getName() : null,
                            task.diff() != null ? task.diff().getName() : null,
                            input, image, output, skipFiles
                    );
                }
                case NETWORK_SEND -> runNetworkSend(task.perm(), task.diff(), input, task.targetIp());
                case NETWORK_RECEIVE -> {
                    NetworkTransferManager.startDiscoveryListener();
                    runNetworkReceive(output);
                }
            }
            AppLogger.info("Операция успешно завершена.");
        } catch (Throwable t) {
            String safeMsg = ErrorHandler.handle(t);
            AppLogger.error("Операция аварийно завершена", t);
            view.showError(safeMsg);
        }
    }

    public List<String> discoverNetworkDevices() {
        AppLogger.info("Поиск устройств в сети...");
        List<String> ips = NetworkTransferManager.discoverReceivers(2500);
        AppLogger.info("Найдено устройств: " + ips.size());
        return ips;
    }

    private FractalChaosCipher createCipher(String id, byte[] masterKey, String permName, String diffName, boolean parallel) {
        Map<String, Double> permParams = new HashMap<>(CipherUtils.buildPermParams(masterKey, permName));
        Map<String, Double> diffParams = new HashMap<>(CipherUtils.buildDiffParams(masterKey, diffName));
        double parallelFlag = parallel ? 1.0 : 0.0;
        permParams.put("isParallel", parallelFlag);
        diffParams.put("isParallel", parallelFlag);

        return new FractalChaosCipher(
                id,
                permName + "+" + diffName,
                permutationFactory.get(permName),
                diffusionFactory.get(diffName),
                permParams,
                diffParams
        );
    }

    private void runNetworkSend(PermutationMode perm, DiffusionMode diff, File inputFile, String targetIp) {
        if (targetIp == null || targetIp.isBlank()) {
            notifyUser("Введите IP-адрес получателя.");
            return;
        }
        if (inputFile == null || perm == null || diff == null) {
            notifyUser("Для отправки нужен файл, перестановка и диффузия.");
            return;
        }

        AppLogger.info("Сетевой режим: ОТПРАВИТЕЛЬ -> " + targetIp);

        try (NetworkTransferManager.SenderSession session =
                     NetworkTransferManager.connectAsSender(targetIp, NetworkTransferManager.DEFAULT_PORT, new EcdhKeyExchange())) {

            byte[] masterKey = session.getMasterKey();
            Image image = Image.loadFromFile(inputFile.getName(), inputFile.getName(), inputFile);

            FractalChaosCipher cipher = createCipher("net", masterKey, perm.getName(), diff.getName(), true);
            Image encrypted = handleEncrypt(cipher, image);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(encrypted.getImage(), "png", baos);
            session.sendPacket(new NetworkTransferManager.NetworkPacket(
                    perm.getName(), diff.getName(), inputFile.getName(), baos.toByteArray()
            ));

            File localEncrypted = new File(inputFile.getParent(), CipherUtils.safeStem(inputFile.getName()) + "_encrypted_net.png");
            ImageIO.write(encrypted.getImage(), "png", localEncrypted);

            if (onResultReady != null) onResultReady.accept(localEncrypted);
            AppLogger.info("Файл отправлен получателю " + targetIp);
            notifyUser("Файл успешно отправлен на " + targetIp + "\nЗашифрованная копия: " + localEncrypted.getName());
        } catch (Exception e) {
            AppLogger.error("Ошибка сетевого режима (Отправитель)", e);
            notifyUser("Сетевая ошибка: " + e.getMessage());
        }
    }

    private void runNetworkReceive(File outputDir) {
        AppLogger.info("Сетевой режим: ПОЛУЧАТЕЛЬ (порт " + NetworkTransferManager.DEFAULT_PORT + ")");
        notifyUser("Ожидание подключения отправителя на порту " + NetworkTransferManager.DEFAULT_PORT + "...");

        try (NetworkTransferManager.ReceiverSession session =
                     NetworkTransferManager.openAsReceiver(NetworkTransferManager.DEFAULT_PORT, new EcdhKeyExchange())) {

            byte[] masterKey = session.getMasterKey();
            NetworkTransferManager.NetworkPacket packet = session.receivePacket();

            BufferedImage encryptedBuffered = ImageIO.read(new ByteArrayInputStream(packet.encryptedImageBytes()));
            Image encryptedImage = new Image("net_in", packet.originalFileName(), encryptedBuffered, packet.encryptedImageBytes().length, "png");

            FractalChaosCipher cipher = createCipher("net", masterKey, packet.permutationName(), packet.diffusionName(), true);
            Image decryptedImage = handleDecrypt(cipher, encryptedImage);

            File saveDir = (outputDir != null) ? outputDir : new File(".");
            File outFile = new File(saveDir, "received_" + packet.originalFileName());
            ImageIO.write(decryptedImage.getImage(), "png", outFile);

            if (onResultReady != null) onResultReady.accept(outFile);
            AppLogger.info("Файл получен и расшифрован: " + outFile.getAbsolutePath());
            notifyUser("Файл успешно получен и сохранен:\n" + outFile.getAbsolutePath());
        } catch (Exception e) {
            AppLogger.error("Ошибка сетевого режима (Получатель)", e);
            notifyUser("Сетевая ошибка: " + e.getMessage());
        }
    }

    private void runSingle(CipherMode mode, String permutationName, String diffusionName,
                           File inputFile, Image image, File outputDir, Set<File> skipFiles) {
        boolean isDecrypt = (mode == CipherMode.DECRYPT);
        File saveDir = (outputDir != null) ? outputDir : inputFile.getParentFile();

        File targetFile = isDecrypt
                ? new File(saveDir, CipherUtils.baseName(inputFile.getName()).replace(CipherUtils.ENCRYPTED_SUFFIX, "") + "_decrypted.png")
                : new File(saveDir, CipherUtils.safeStem(inputFile.getName()) + CipherUtils.ENCRYPTED_SUFFIX + ".png");

        if (skipFiles.contains(inputFile)) {
            AppLogger.info("Пропущено: " + inputFile.getName());
            return;
        }

        byte[] masterKey;
        if (isDecrypt) {
            File keyFile = resolveLoadKeyFile(inputFile);
            if (!keyFile.exists()) {
                throw new InvalidInputException("Файл ключа не найден: " + keyFile.getAbsolutePath());
            }
            try {
                EncryptionKey key = KeyManager.loadKey(keyFile);
                masterKey = key.masterKey;
                permutationName = key.permutationSourceName;
                diffusionName = key.diffusionSourceName;
            } catch (Exception e) {
                throw new RuntimeException("Ошибка чтения ключа: " + e.getMessage(), e);
            }
        } else {
            File keyFile = resolveSaveKeyFile(targetFile);
            masterKey = new byte[32];
            new SecureRandom().nextBytes(masterKey);
            try {
                KeyManager.saveKey(new EncryptionKey(masterKey, permutationName, diffusionName), keyFile);
            } catch (IOException e) {
                throw new RuntimeException("Не удалось сохранить ключ: " + e.getMessage(), e);
            }
        }

        FractalChaosCipher cipher = createCipher("c1", masterKey, permutationName, diffusionName, true);
        Image result = isDecrypt ? handleDecrypt(cipher, image) : handleEncrypt(cipher, image);

        try {
            ImageIO.write(result.getImage(), "png", targetFile);
            AppLogger.info((isDecrypt ? "Расшифровано: " : "Зашифровано: ") + targetFile.getName());
            if (onResultReady != null) onResultReady.accept(targetFile);
        } catch (IOException e) {
            throw new RuntimeException("Ошибка сохранения: " + e.getMessage(), e);
        }
    }

    private void runBatchEncrypt(String permutationName, String diffusionName,
                                 File inputDir, File outputDir, Set<File> skipFiles) {
        if (inputDir == null || outputDir == null) return;

        File[] files = inputDir.listFiles(f -> f.isFile() && CipherUtils.isImageToEncrypt(f.getName()));
        if (files == null || files.length == 0) {
            view.showError("В папке нет изображений для шифрования.");
            return;
        }

        Arrays.sort(files);
        long startTime = System.currentTimeMillis();
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger skipped = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        Arrays.stream(files).parallel().forEach(file -> {
            if (skipFiles.contains(file)) {
                skipped.incrementAndGet();
                return;
            }
            File targetImage = new File(outputDir, CipherUtils.safeStem(file.getName()) + CipherUtils.ENCRYPTED_SUFFIX + ".png");
            try {
                Image input = Image.loadFromFile(file.getName(), file.getName(), file);
                byte[] masterKey = new byte[32];
                new SecureRandom().nextBytes(masterKey);
                KeyManager.saveKey(new EncryptionKey(masterKey, permutationName, diffusionName), resolveSaveKeyFile(targetImage));
                FractalChaosCipher cipher = createCipher("batch", masterKey, permutationName, diffusionName, false);
                Image result = handleEncrypt(cipher, input);
                ImageIO.write(result.getImage(), "png", targetImage);
                ok.incrementAndGet();
            } catch (Throwable t) {
                AppLogger.error("Ошибка пакетного шифрования: " + file.getName(), t);
                failed.incrementAndGet();
            }
        });

        AppLogger.info(String.format("Пакетное шифрование завершено за %d мс. Успешно: %d, Пропущено: %d, Ошибок: %d",
                System.currentTimeMillis() - startTime, ok.get(), skipped.get(), failed.get()));
    }

    private void runBatchDecrypt(File inputDir, File outputDir, Set<File> skipFiles) {
        if (inputDir == null || outputDir == null) return;

        File[] files = inputDir.listFiles(f -> f.isFile() && f.getName().endsWith(CipherUtils.ENCRYPTED_SUFFIX + ".png"));
        if (files == null || files.length == 0) {
            view.showError("В папке нет зашифрованных изображений (*_encrypted.png).");
            return;
        }

        Arrays.sort(files);
        long startTime = System.currentTimeMillis();
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger skipped = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        Arrays.stream(files).parallel().forEach(file -> {
            if (skipFiles.contains(file)) {
                skipped.incrementAndGet();
                return;
            }
            String decName = CipherUtils.baseName(file.getName()).replace(CipherUtils.ENCRYPTED_SUFFIX, "") + "_decrypted.png";
            File targetImage = new File(outputDir, decName);
            try {
                File keyFile = resolveLoadKeyFile(file);
                if (!keyFile.exists()) {
                    throw new InvalidInputException("Ключ не найден: " + keyFile.getName());
                }
                EncryptionKey key = KeyManager.loadKey(keyFile);
                FractalChaosCipher cipher = createCipher("batch", key.masterKey, key.permutationSourceName, key.diffusionSourceName, false);
                Image input = Image.loadFromFile(file.getName(), file.getName(), file);
                Image result = handleDecrypt(cipher, input);
                ImageIO.write(result.getImage(), "png", targetImage);
                ok.incrementAndGet();
            } catch (Throwable t) {
                AppLogger.error("Ошибка пакетной расшифровки: " + file.getName(), t);
                failed.incrementAndGet();
            }
        });

        AppLogger.info(String.format("Пакетная расшифровка завершена за %d мс. Успешно: %d, Пропущено: %d, Ошибок: %d",
                System.currentTimeMillis() - startTime, ok.get(), skipped.get(), failed.get()));
    }

    private File resolveSaveKeyFile(File targetImage) {
        File defaultKey = KeyManager.getKeyFile(targetImage);
        Path customKeysDir = AppSettings.getKeysDir();
        if (customKeysDir != null) {
            return new File(AppSettings.ensureDir(customKeysDir), defaultKey.getName());
        }
        return defaultKey;
    }

    private File resolveLoadKeyFile(File encryptedImage) {
        File adjacentKey = KeyManager.getKeyFile(encryptedImage);
        if (adjacentKey.exists()) return adjacentKey;
        Path customKeysDir = AppSettings.getKeysDir();
        if (customKeysDir != null) {
            File customKey = new File(customKeysDir.toFile(), adjacentKey.getName());
            if (customKey.exists()) return customKey;
        }
        return adjacentKey;
    }

    private void runBenchmark(File inputFile) {
        List<File> imagesToProcess = new ArrayList<>();
        if (inputFile.isDirectory()) {
            File[] files = inputFile.listFiles(f -> f.isFile() && CipherUtils.isImageToEncrypt(f.getName()));
            if (files != null) imagesToProcess.addAll(Arrays.asList(files));
        } else if (inputFile.isFile()) {
            imagesToProcess.add(inputFile);
        }

        if (imagesToProcess.isEmpty()) {
            view.showError("Не найдено изображений для бенчмарка.");
            return;
        }

        List<BenchmarkResult> allResults = Collections.synchronizedList(new ArrayList<>());

        for (int seed = 0; seed < BENCHMARK_KEYS; seed++) {
            byte[] masterKey = makeKey(seed);
            for (File file : imagesToProcess) {
                try {
                    Image image = Image.loadFromFile(file.getName(), file.getName(), file);
                    allResults.addAll(handleBenchmarkPermutationOnly(image, masterKey, seed));
                    allResults.addAll(handleBenchmarkDiffusionOnly(image, masterKey, seed));
                    allResults.addAll(handleBenchmarkFull(image, masterKey, seed));
                } catch (Throwable t) {
                    AppLogger.error("Ошибка бенчмарка: " + file.getName() + " (seed=" + seed + ")", t);
                }
            }
        }

        try {
            String csvBaseName = inputFile.isDirectory() ? inputFile.getName() : "single_image";
            CsvExporter.export(allResults, "benchmark_" + csvBaseName);
        } catch (IOException e) {
            AppLogger.error("Не удалось сохранить CSV", e);
        }

        view.showBenchmarkResults(allResults);
    }

    private static byte[] makeKey(int seed) {
        byte[] key = new byte[32];
        new Random(seed).nextBytes(key);
        return key;
    }

    public Image handleEncrypt(Cipher cipher, Image input) {
        cipher.setImageInput(input);
        cipher.encrypt();
        return cipher.getImageOutput();
    }

    public Image handleDecrypt(Cipher cipher, Image input) {
        cipher.setImageInput(input);
        cipher.decrypt();
        return cipher.getImageOutput();
    }

    public List<BenchmarkResult> handleBenchmarkPermutationOnly(Image image, byte[] masterKey, int keySeed) {
        return BenchmarkRunner.runPermutationOnly(permutationFactory, image, masterKey, keySeed);
    }

    public List<BenchmarkResult> handleBenchmarkDiffusionOnly(Image image, byte[] masterKey, int keySeed) {
        return BenchmarkRunner.runDiffusionOnly(diffusionFactory, image, masterKey, keySeed);
    }

    public List<BenchmarkResult> handleBenchmarkFull(Image image, byte[] masterKey, int keySeed) {
        return BenchmarkRunner.runFull(permutationFactory, diffusionFactory, image, masterKey, keySeed);
    }
}