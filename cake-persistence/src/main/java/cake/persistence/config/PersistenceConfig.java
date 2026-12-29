package cake.persistence.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import javax.lang.model.SourceVersion;

import cake.core.configuration.ConfigurationClass;

/**
 * Configuration holder for Cake Persistence, specifying which entity packages to scan
 * and how schema mapping should be handled.
 */
public class PersistenceConfig implements ConfigurationClass {

    public static String baseKey() {
        return "cake.persistence.config";
    }

    public enum Mapping {
        EXISTED, CREATED, UPDATABLE

    }

    private final Set<String> persistedPackages = new LinkedHashSet<>();
    private Mapping mapping = Mapping.EXISTED;

    /**
     * Returns an unmodifiable snapshot of the configured entity package names.
     */
    public Set<String> getPersistedPackage() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(persistedPackages));
    }

    public void setPersistedPackages(Set<String> persistedPackages) {
        if(persistedPackages != null && !persistedPackages.isEmpty()) {
            this.persistedPackages.clear();
            this.persistedPackages.addAll(persistedPackages); 
        }
    }

    /** Setter overload for callers that already have a validated Set. */
    public void setPersistedPackages(String packages) {
        if(packages != null && !packages.isEmpty()) {
            Arrays.stream(packages.split(",")).forEach(persistedPackages::add);
        }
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

    public String getMapping() {
        return mapping.toString();
    }

    public void setMapping(Mapping mapping) {
        this.mapping = Objects.requireNonNull(mapping, "Mapping must not be null");
    }

    public void setMapping(String mapping) {
        if (mapping == null || mapping.isBlank()) {
            this.mapping = Mapping.EXISTED;
            return;
        }

        try {
            this.mapping = Mapping.valueOf(mapping.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid mapping '" + mapping + "'. Allowed: "
                            + java.util.Arrays.toString(Mapping.values()), e);
        }
    }
}
