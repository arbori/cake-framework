package cake.persistence.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.lang.model.SourceVersion;

/**
 * Configuration holder for Cake Persistence, specifying which entity packages to scan
 * and how schema mapping should be handled.
 */
public class PersistenceConfig {
    public enum Mapping {
        EXISTED, CREATED, UPDATABLE
    }

    private final Set<String> persistedPackages = new LinkedHashSet<>();
    private Mapping mapping = Mapping.EXISTED;

    /**
     * Returns an unmodifiable snapshot of the configured entity package names.
     */
    public List<String> getPersistedPackage() {
        return List.copyOf(persistedPackages);
    }

    /**
     * Registers a Java package name containing persisted entities.
     *
     * @param packageName A valid, non-blank Java package name (e.g., {@code "com.example.entity"}).
     * @throws NullPointerException     if {@code packageName} is {@code null}.
     * @throws IllegalArgumentException if {@code packageName} is blank or not a valid Java package name.
     */
    public void addPersistedPackage(String packageName) {
        Objects.requireNonNull(packageName, "Persisted package must not be null");
        if (packageName.isBlank() || !SourceVersion.isName(packageName)) {
            throw new IllegalArgumentException("The persistent package '" + packageName + "' is invalid");
        }

        this.persistedPackages.add(packageName);
    }

    public Mapping getMapping() {
        return mapping;
    }

    public void setMapping(Mapping mapping) {
        this.mapping = Objects.requireNonNull(mapping, "Mapping must not be null");
    }
}
