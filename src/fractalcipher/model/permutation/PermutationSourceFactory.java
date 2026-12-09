package fractalcipher.model.permutation;

import fractalcipher.exception.UnsupportedSourceException;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class PermutationSourceFactory {

    private final Map<String, PermutationSource> sources = new HashMap<>();

    public PermutationSourceFactory() {
        register(new MandelbrotPermutation());
        register(new JuliaPermutation());
        register(new CantorPermutation());
        register(new BurningShipPermutation());
        register(new SierpinskiPermutation());
        register(new DragonPermutation());
        register(new IdentityPermutation());
    }

    public void clear() {
        sources.clear();
    }

    public void register(PermutationSource source) {
        sources.put(source.getName(), source);
    }

    public PermutationSource get(String name) {
        PermutationSource source = sources.get(name);
        if (source == null) {
            throw new UnsupportedSourceException("Неизвестный источник перестановки: " + name);
        }
        return source;
    }

    public Set<String> availableNames() {
        return sources.keySet();
    }
}
