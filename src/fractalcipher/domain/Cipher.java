package fractalcipher.domain;

public abstract class Cipher {

    protected final String id;
    protected final String name;

    protected Image imageInput;
    protected Image imageOutput;

    protected Cipher(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public void setImageInput(Image imageInput) {
        this.imageInput = imageInput;
    }

    public Image getImageOutput() {
        return imageOutput;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public final void encrypt() {
        preprocess();
        process();
        postprocess();
    }

    public abstract void decrypt();

    protected abstract void preprocess();

    protected abstract void process();

    protected abstract void postprocess();
}
