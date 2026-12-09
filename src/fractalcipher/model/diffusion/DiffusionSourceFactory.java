package fractalcipher.model.diffusion;

import fractalcipher.exception.UnsupportedSourceException;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class DiffusionSourceFactory {

    private final Map<String, DiffusionSource> sources = new HashMap<>();

    public DiffusionSourceFactory() {
        register(new LogisticMapDiffusion());
        register(new HenonMapDiffusion());
        register(new LorenzDiffusion());
        register(new RosslerDiffusion());
        register(new ArnoldMapDiffusion());
        register(new TentMapDiffusion());
        register(new NullDiffusion());
    }

    public void clear() {
        sources.clear();
    }

    public void register(final DiffusionSource source) {
        sources.put(source.getName(), source);
    }

    public DiffusionSource get(final String name) {
        final DiffusionSource source = sources.get(name);
        if (source == null) {
            throw new UnsupportedSourceException("Неизвестный источник диффузии: " + name);
        }
        return source;
    }

    public Set<String> availableNames() {
        return sources.keySet();
    }
}
