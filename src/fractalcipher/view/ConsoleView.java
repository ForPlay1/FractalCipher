package fractalcipher.view;

import fractalcipher.domain.Image;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class ConsoleView implements ImageView {

    private final Scanner scanner = new Scanner(System.in);

    @Override
    public Image requestInputImage() {
        System.out.print("Путь к изображению: ");
        String path = scanner.nextLine().trim();
        File file = new File(path);
        try {
            return Image.loadFromFile(file.getName(), file.getName(), file);
        } catch (IOException e) {
            showError("Не удалось прочитать файл: " + e.getMessage());
            return null;
        }
    }

    @Override
    public File requestFolder() {
        System.out.print("Путь к папке с изображениями: ");
        String path = scanner.nextLine().trim();
        File dir = new File(path);
        if (!dir.isDirectory()) {
            showError("Это не папка или она не существует: " + path);
            return null;
        }
        return dir;
    }

    @Override
    public String requestMode() {
        System.out.print("Режим (encrypt / decrypt / benchmark / bencrypt / bendecrypt): ");
        return scanner.nextLine().trim();
    }

    @Override
    public String requestPermutationName() {
        System.out.print("Источник перестановки (mandelbrot / julia / cantor / burning ship): ");
        return scanner.nextLine().trim();
    }

    @Override
    public String requestDiffusionName() {
        System.out.print("Источник диффузии (logistic / henon / tent / lorenz / rossler / arnold / null): ");
        return scanner.nextLine().trim();
    }

    @Override
    public void showResult(Image result) {
        System.out.printf("Готово: %s [%s, %s, ч/б: %b]%n",
                result.getName(),
                result.getResolution(),
                result.getFileType(),
                result.isBlackAndWhite());

        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Результат");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.add(new JLabel(new ImageIcon(result.getImage())));
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    @Override
    public void showBenchmarkResults(List<?> results) {
        System.out.println("Результаты сравнения:");
        for (Object r : results) {
            System.out.println(r);
        }
    }

    @Override
    public void showError(String message) {
        System.out.println("[Ошибка] " + message);
    }
}
