package cake.core.configuration;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import cake.core.content.Conversion;

/**
 * Layered configuration facade.
 *
 * <p>Holds a single {@link ConfigNode} tree. Configuration sources are applied
 * in the order given to the constructor; later sources override leaves set by
 * earlier ones. The conventional order is code defaults, then a standard file,
 * then {@code -D} system properties.</p>
 *
 * <p>Two directions of use, both reflection-driven over declared fields (no
 * heritage):</p>
 * <ul>
 *   <li>{@link #addConfig(String, Object)} — flatten a bean into the tree,
 *       one leaf per field.</li>
 *   <li>{@link #retrieveConfig(String, Object)} — fill an object's leaf
 *       fields from the subtree at {@code key}, converting each leaf with
 *       {@link Conversion} according to the field's declared type.</li>
 * </ul>
 *
 * <p>The tree is String-only and format-agnostic; conversion happens only in
 * {@code retrieveConfig}, driven by the target field's type.</p>
 *
 * @since 0.0.45
 */
public class Configuration {

    private final ConfigNode root = new ConfigNode();

    // ------------------------------------------------------------ constructors

    public Configuration() {
    }

    public Configuration(List<ConfigSource> sources) {
        Objects.requireNonNull(sources, "sources must not be null");
        for (ConfigSource s : sources) {
            Objects.requireNonNull(s, "source must not be null");
            s.accept(this);
        }
    }

    public Configuration(ConfigSource codeDefaults,
                         ConfigSource fileSource,
                         ConfigSource systemProperties) {
        this(List.of(codeDefaults, fileSource, systemProperties));
    }

    public ConfigNode root() {
        return root;
    }

    /** Applies a single source now. */
    public void apply(ConfigSource source) {
        Objects.requireNonNull(source, "source must not be null");
        source.accept(this);
    }

    /** Applies a {@link Properties} instance as flat keys. */
    public void applyProperties(Properties properties) {
        for (String name : properties.stringPropertyNames()) {
            root.put(name, properties.getProperty(name));
        }
    }

    // --------------------------------------------------------------- addConfig

    /**
     * Flattens {@code configObject} into the tree under {@code key}. Each
     * declared (non-static, non-synthetic) field becomes a leaf at
     * {@code key + "." + fieldName}; nested beans are recursed into. Null
     * fields are stored with {@link ConfigNode#putNull}. Superclass fields are
     * ignored (no heritage).
     */
    public <T> void addConfig(String key, T configObject) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("key must not be null or empty");
        }
        if (configObject == null) {
            throw new IllegalArgumentException("configObject must not be null");
        }
        writeBean(key, configObject);
    }

    /**
     * Flattens {@code configObject} into the subtree named by its class's
     * {@code baseKey()} (see {@link ConfigurationClass#resolveBaseKey}).
     */
    public <T extends ConfigurationClass> void addConfig(T configObject) {
        if (configObject == null) {
            throw new IllegalArgumentException("configObject must not be null");
        }

        String key = ConfigurationClass.resolveBaseKey(configObject.getClass());

        addConfig(key, configObject);
    }

    private void writeBean(String prefix, Object bean) {
        for (Field f : declaredFields(bean.getClass())) {
            Object value = readField(f, bean);
            String path = prefix + "." + f.getName();
            if (value == null) {
                root.putNull(path);
            } else if (isConfigBean(f.getType())) {
                writeBean(path, value);
            } else {
                root.put(path, value.toString());
            }
        }
    }

    // ---------------------------------------------------------- retrieveConfig

    /**
     * Fills {@code target} from the subtree at {@code key} and returns it.
     *
     * <p>Each declared leaf field of {@code target}'s class is matched to the
     * tree leaf at {@code key + "." + fieldName}. If the leaf is present, its
     * String is converted to the field's declared type via
     * {@link Conversion#convert} and written to the field. If the leaf is
     * absent, the field is left untouched — so defaults set in the object
     * survive when no level configured that key. Nested beans are recursed
     * into. Superclass fields are ignored (no heritage).</p>
     *
     * @throws IllegalArgumentException if {@code key} is null or {@code target}
     *                                  is null
     * @throws ClassCastException       if a leaf cannot be converted to the
     *                                  field's declared type
     */
    public <T> T retrieveConfig(String key, T target) {
        if (key == null) {
            throw new IllegalArgumentException("key must not be null");
        }
        if (target == null) {
            throw new IllegalArgumentException("target must not be null");
        }
        readBean(key.isEmpty() ? root : root.getNode(key), key, target);
        return target;
    }

    /**
     * Fills {@code target} from the subtree named by its class's
     * {@code baseKey()}.
     */
    public <T extends ConfigurationClass> T retrieveConfig(T target) {
        if (target == null) {
            throw new IllegalArgumentException("target must not be null");
        }
        String key = ConfigurationClass.resolveBaseKey(target.getClass());
        return retrieveConfig(key, target);
    }

    private void readBean(ConfigNode node, String prefix, Object bean) {
        for (Field f : declaredFields(bean.getClass())) {
            if (isConfigBean(f.getType())) {
                Object nested = readField(f, bean);
                if (nested == null) {
                    nested = instantiate(f.getType());
                    writeField(f, bean, nested);
                }
                readBean(node.getNode(f.getName()),
                         prefix + "." + f.getName(),
                         nested);
            } else {
                Optional<String> raw = node.get(f.getName());
                if (raw.isPresent()) {
                    Object converted = Conversion.convert(raw.get(), boxed(f.getType()));
                    writeField(f, bean, converted);
                }
                // absent: leave the field's current value (default) intact
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private static List<Field> declaredFields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        for (Field f : type.getDeclaredFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || f.isSynthetic()) {
                continue;
            }
            out.add(f);
        }
        return out;
    }

    private static Object readField(Field f, Object instance) {
        try {
            f.setAccessible(true);
            return f.get(instance);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(
                    "Cannot read field '" + f.getName() + "' of "
                            + instance.getClass().getName(), e);
        }
    }

    private static void writeField(Field f, Object instance, Object value) {
        try {
            f.setAccessible(true);
            f.set(instance, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(
                    "Cannot write field '" + f.getName() + "' of "
                            + instance.getClass().getName(), e);
        }
    }

    private static Object instantiate(Class<?> type) {
        try {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Nested configuration class '" + type.getName()
                            + "' needs a no-arg constructor", e);
        }
    }

    /**
     * {@code Conversion.convert} dispatches on the boxed target type, so a
     * primitive field such as {@code int} must be looked up as
     * {@code Integer.class}.
     */
    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == int.class)     return Integer.class;
        if (type == long.class)    return Long.class;
        if (type == short.class)   return Short.class;
        if (type == byte.class)    return Byte.class;
        if (type == double.class)  return Double.class;
        if (type == float.class)   return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == char.class)    return Character.class;
        throw new IllegalArgumentException("Unsupported primitive: " + type);
    }

    private static boolean isConfigBean(Class<?> type) {
        if (type.isPrimitive() || type.isEnum()) {
            return false;
        }
        if (type == String.class
                || Number.class.isAssignableFrom(type)
                || type == Boolean.class
                || type == Character.class
                || type == java.util.UUID.class
                || type.getName().startsWith("java.time.")) {
            return false;
        }
        return true;
    }
}