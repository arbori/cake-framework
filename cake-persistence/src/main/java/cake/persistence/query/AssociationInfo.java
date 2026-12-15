package cake.persistence.query;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;

import cake.persistence.exception.AssociationException;

/**
 * AssociationInfo
 */
public class AssociationInfo {
    private final boolean isFinal;
    private final boolean thereIsConstructor;
    private final boolean thereIsSetter;
    private final String fieldName;
    private final boolean required;

    public AssociationInfo(Class<?> entity, Class<?> associated, boolean required) throws AssociationException {
        this.required = required;

        Field assocField = Arrays.stream(entity.getDeclaredFields())
            .filter(f -> f.getType().equals(associated))
            .findFirst()
            .orElseThrow(() -> new AssociationException(String.format(
                "No field of type %s on %s (association lookup for %s)",
                associated.getSimpleName(), entity.getSimpleName(), associated.getName())));

        isFinal = Modifier.isFinal(assocField.getModifiers());
        fieldName = assocField.getName();

        thereIsConstructor = Arrays.stream(entity.getConstructors()).filter(c -> {
            var paramTypes = c.getParameterTypes();

            for (int p = 0; p < paramTypes.length; p++) {
                if (paramTypes[p].equals(associated)) {
                    return true;
                }
            }

            return false;
        }).findAny().isPresent();

        String setterName = "set" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
        thereIsSetter = Arrays.stream(entity.getDeclaredMethods())
            .filter(m -> m.getName().equals(setterName)
                    && m.getParameterCount() == 1
                    && m.getParameterTypes()[0].equals(associated))
            .findAny()
            .isPresent();

        if (isFinal && thereIsSetter) {
            throw new AssociationException(
                entity.getSimpleName() + "." + fieldName + " is final but has a setter — contradictory POJO");
        }
    }

    public boolean hydrateViaSetter() {
        return thereIsSetter;
    }

    public boolean hydrateViaConstructor() {
        return !thereIsSetter && thereIsConstructor;
    }

    public boolean hydrateViaField() {
        return !thereIsSetter && !thereIsConstructor && !isFinal;
    }

    public boolean isRequired() {
        return required;
    }

    public String getFieldName() {
        return fieldName;
    }
}
