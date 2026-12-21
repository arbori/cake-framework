package cake.persistence.entity;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import cake.core.content.StyleCase;

/**
 * Describes an entity's persistence metadata so a concrete {@code PersistenceBroker}
 * knows its target name, how instances are identified, and which properties are persisted.
 *
 * @param type          The entity Java class.
 * @param logicalName   The snake_case name used by the persistence engine (e.g., {@code "customer"}).
 * @param keyProperties Property names that uniquely identify an entity instance (e.g., {@code ["customerId"]}).
 * @param properties    Descriptors of the read/write properties to persist.
 */
public record EntityDescriptor(
        Class<?> type,
        String logicalName,
        List<String> keyProperties,
        List<PropertyDescriptor> properties
) {
    /**
     * Describes a single persisted property of an entity.
     *
     * @param name        The JavaBean property name (e.g., {@code "taxDocument"}).
     * @param logicalName The snake_case name used by the persistence engine (e.g., {@code "tax_document"}).
     * @param type        The property's Java type.
     */
    public record PropertyDescriptor(
            String name,
            String logicalName,
            Class<?> type
    ) {}

    /**
     * Creates an {@link EntityDescriptor} by inspecting the given entity class.
     *
     * @param type The entity class to inspect; must not be {@code null}.
     */
    public EntityDescriptor(Class<?> type) {
        this(
                Objects.requireNonNull(type, "Entity type must not be null"),
                StyleCase.toSnakeCase(type.getSimpleName()),
                extractKeyProperties(type),
                extractPropertyDescriptors(type)
        );
    }

    /**
     * Extracts the key property names from read/write properties whose names end with {@code "Id"}.
     */
    private static List<String> extractKeyProperties(Class<?> type) {
        return extractPropertyDescriptors(type).stream()
                .map(PropertyDescriptor::name)
                .filter(name -> name.endsWith("Id"))
                .toList();
    }

    /**
     * Extracts descriptors for all read/write JavaBean properties on {@code type}, sorted by property name.
     */
    private static List<PropertyDescriptor> extractPropertyDescriptors(Class<?> type) {
        return Arrays.stream(type.getMethods())
                .filter(m -> !Modifier.isStatic(m.getModifiers())
                        && m.getName().startsWith("set")
                        && m.getName().length() > 3
                        && m.getParameterCount() == 1)
                .filter(m -> hasMatchingGetter(type, m.getName().substring(3), m.getParameterTypes()[0]))
                .map(m -> {
                    String name = decapitalize(m.getName().substring(3));
                    Class<?> paramType = m.getParameterTypes()[0];
                    return new PropertyDescriptor(name, StyleCase.toSnakeCase(name), paramType);
                })
                .sorted(Comparator.comparing(PropertyDescriptor::name))
                .toList();
    }

    private static boolean hasMatchingGetter(Class<?> type, String capitalizedName, Class<?> expectedType) {
        if (hasZeroArgMethod(type, "get" + capitalizedName, expectedType)) {
            return true;
        }
        return (expectedType == boolean.class || expectedType == Boolean.class)
                && hasZeroArgMethod(type, "is" + capitalizedName, expectedType);
    }

    private static boolean hasZeroArgMethod(Class<?> type, String methodName, Class<?> expectedReturnType) {
        try {
            Method getter = type.getMethod(methodName);
            return !Modifier.isStatic(getter.getModifiers())
                    && getter.getReturnType().equals(expectedReturnType);
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static String decapitalize(String capitalized) {
        return Character.toLowerCase(capitalized.charAt(0)) + capitalized.substring(1);
    }
}
