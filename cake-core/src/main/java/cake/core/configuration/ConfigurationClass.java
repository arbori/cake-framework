package cake.core.configuration;

/**
 * Contract for classes that map onto a subtree of the configuration tree.
 *
 * <p>The class-level tree path is read from a {@code public static String
 * baseKey()} method declared on the implementing class. The interface supplies
 * the framework default ({@value #DEFAULT_BASE_KEY}); a class that wants its
 * own path re-declares {@code baseKey()} itself:</p>
 *
 * <pre>{@code
 * public class CakeWebConfig implements ConfigurationClass {
 *     public static String baseKey() { return "cake.web.server"; }
 *     // ...
 * }
 * }</pre>
 *
 * <p>Because {@code baseKey()} is static, it is <em>not</em> polymorphic
 * through the interface. The framework therefore never calls
 * {@code ConfigurationClass.baseKey()} on behalf of a subclass; it resolves
 * the key via {@link #resolveBaseKey(Class)} on the concrete class, which
 * finds the most specific declaration:</p>
 *
 * <ul>
 *   <li>if the class declares its own {@code public static String baseKey()},
 *       that value is used;</li>
 *   <li>otherwise {@link #DEFAULT_BASE_KEY} is used.</li>
 * </ul>
 *
 * <p>The key never carries a trailing dot; the framework joins it with
 * {@code "."} and a field name when reading or writing leaves.</p>
 *
 * @since 0.0.45
 */
public interface ConfigurationClass {

    /** Framework-wide default base key. */
    String DEFAULT_BASE_KEY = "cake.core";

    /**
     * Interface-level default. Classes that want their own key re-declare
     * {@code public static String baseKey()} themselves; this method is the
     * fallback the framework uses when a class does not.
     *
     * @return the default base key
     */
    static String baseKey() {
        return DEFAULT_BASE_KEY;
    }

    /**
     * Resolves the base key for {@code type}: the class's own
     * {@code public static String baseKey()} if declared, otherwise
     * {@link #DEFAULT_BASE_KEY}.
     *
     * @param type a class implementing this interface
     * @return the base key, never {@code null} or empty
     * @throws IllegalStateException if the class declares a {@code baseKey()}
     *                               that does not return a non-empty String
     */
    static String resolveBaseKey(Class<?> type) {
        try {
            var m = type.getMethod("baseKey");     // public static String baseKey()
            Object v = m.invoke(null);
            if (!(v instanceof String s) || s.isEmpty()) {
                throw new IllegalStateException(
                        type.getName() + ".baseKey() must return a non-empty String");
            }
            return s;
        } catch (NoSuchMethodException e) {
            return DEFAULT_BASE_KEY;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Cannot invoke baseKey() on " + type.getName(), e);
        }
    }
}