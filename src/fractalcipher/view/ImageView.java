package fractalcipher.view;

import fractalcipher.domain.Image;

import java.io.File;
import java.util.List;

public interface ImageView {

    Image requestInputImage();

    File requestFolder();

    String requestMode();

    String requestPermutationName();

    String requestDiffusionName();

    void showResult(Image result);

    void showBenchmarkResults(List<?> results);

    void showError(String message);
}
