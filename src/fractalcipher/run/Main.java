package fractalcipher.run;

import fractalcipher.controller.CipherController;
import fractalcipher.exception.ErrorHandler;
import fractalcipher.view.MainView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Main extends Application {

    private final CipherController controller = new CipherController();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "cipher-worker");
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public void start(Stage stage) {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                ErrorHandler.handle(e);
            } catch (Throwable ignored) {
                e.printStackTrace();
            }
        });

        try {
            MainView view = new MainView(controller);

            controller.setOnResultReady(resultFile ->
                    Platform.runLater(() -> view.onOperationCompleted(resultFile))
            );
            controller.setOnMessageReady(msg ->
                    Platform.runLater(() -> view.onMessage(msg))
            );
            controller.setOnBenchmarkReady(results ->
                    Platform.runLater(() -> view.onBenchmarkCompleted(results))
            );

            view.setOnAction(task ->
                    executor.submit(() -> {
                        try {
                            controller.processTask(task);
                        } catch (Throwable t) {
                            // === ИЗМЕНЕНО === защита от повторного падения
                            try {
                                ErrorHandler.handle("Критическая ошибка при выполнении задачи", t);
                            } catch (Throwable t2) {
                                t.printStackTrace();
                                t2.printStackTrace();
                            }
                        }
                    })
            );

            try (var iconStream = getClass().getResourceAsStream("/icon.png")) {
                if (iconStream != null) {
                    stage.getIcons().add(new javafx.scene.image.Image(iconStream));
                }
            } catch (Exception ignored) {
            }

            Scene scene = new Scene(view.getRoot(), 1300, 750);
            stage.setTitle("Фрактальное шифрование");
            stage.setScene(scene);
            stage.show();
        } catch (Throwable t) {
            // === ИЗМЕНЕНО === защита от повторного падения
            try {
                String safeMsg = ErrorHandler.handle(t);
                System.err.println(safeMsg);
            } catch (Throwable t2) {
                t.printStackTrace();
            }
            Platform.exit();
        }
    }

    @Override
    public void stop() {
        executor.shutdownNow();
    }

    public static void main(String[] args) {
        try {
            launch(args);
        } catch (Throwable t) {
            try {
                System.err.println(ErrorHandler.handle(t));
            } catch (Throwable t2) {
                t.printStackTrace();
            }
            System.exit(1);
        }
    }
}
