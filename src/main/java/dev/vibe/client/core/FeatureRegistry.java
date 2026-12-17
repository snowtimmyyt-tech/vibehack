package dev.vibe.client.core;

import java.util.*;

public final class FeatureRegistry<T extends Feature> {
    private final Map<String, T> features = new LinkedHashMap<>();

    public void register(T f) {
        String id = f.id();
        if (id == null || !id.matches("[a-z0-9_]+(\\.[a-z0-9_]+)+"))
            throw new IllegalArgumentException("Invalid feature id: " + id);
        if (features.putIfAbsent(id, f) != null)
            throw new IllegalArgumentException("Duplicate feature id: " + id);
    }

    public Collection<T> all() {
        return Collections.unmodifiableCollection(features.values());
    }
}
