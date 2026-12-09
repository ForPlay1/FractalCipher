package fractalcipher.config;

public enum PermutationMode {
    MANDELBROT("mandelbrot"),
    JULIA("julia"),
    CANTOR("cantor"),
    BURNING_SHIP("burning ship"),
    SIERPINSKI("sierpinski"),
    DRAGON("dragon");

    private final String name;

    PermutationMode(String sourceName) {
        this.name = sourceName;
    }

    public String getName() {
        return name;
    }
}
