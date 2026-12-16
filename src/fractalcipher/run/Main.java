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
        try {
            MainView view = new MainView(controller);

            controller.setOnResultReady(resultFile ->
                    Platform.runLater(() -> view.onOperationCompleted(resultFile))
            );
            controller.setOnMessageReady(msg ->
                    Platform.runLater(() -> view.onMessage(msg))
            );

            view.setOnAction(task ->
                    executor.submit(() -> controller.processTask(task))
            );

            Scene scene = new Scene(view.getRoot(), 1300, 750);
            stage.setTitle("Фрактальное шифрование");
            stage.setScene(scene);
            stage.show();
        }  catch(Throwable t){
            String safeMsg = ErrorHandler.handle(t);
            System.err.println(safeMsg);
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
            System.err.println(ErrorHandler.handle(t));
            System.exit(1);
        }
    }
}
