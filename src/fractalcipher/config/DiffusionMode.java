package fractalcipher.config;

public enum DiffusionMode {
    LOGISTIC("logistic"),
    HENON("henon"),
    TENT("tent"),
    LORENZ("lorenz"),
    ROSSLER("rossler"),
    ARNOLD("arnold");

    private final String name;

    DiffusionMode(String sourceName) {
        this.name = sourceName;
    }

    public String getName() {
        return name;
    }
}
