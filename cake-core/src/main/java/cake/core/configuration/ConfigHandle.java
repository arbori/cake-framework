package cake.core.configuration;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Builds a {@link Configuration} from three ordered configuration levels.
 *
 * <h2>Layering</h2>
 * <p>The levels are applied in this order, each overriding the previous one at
 * the same path:</p>
 * <ol>
 *   <li><b>Defaults</b> — a {@link Configuration.ConfigSource} supplied by the
 *       application (the only level the caller writes explicitly).</li>
 *   <li><b>Files</b> — a main configuration file under {@code META-INF/}, plus
 *       an optional environment-specific file of the same type.</li>
 *   <li><b>System properties</b> — every {@code -D} property whose name
 *       contains a dot (e.g. {@code -Dapp.database.user=john}).</li>
 * </ol>
 *
 * <h2>File selection</h2>
 * <p>The framework looks for these main files, in this order:</p>
 * <pre>
 *   META-INF/cake-config.properties
 *   META-INF/cake-config.yaml
 *   META-INF/cake-config.yml
 * </pre>
 * <p>If more than one exists, the <b>newest</b> one (by last-modified time)
 * wins. Ties are broken by the order above, so a properties file beats a yaml
 * file of the same timestamp.</p>
 *
 * <p>The <b>environment</b> is read from the system property
 * {@value #ENV_VAR} if set, otherwise from the process environment variable of
 * the same name. When an environment is defined and the main file is a
 * properties file, the framework also loads
 * {@code META-INF/cake-config-<env>.properties}; when the main file is yaml or
 * yml, it loads {@code META-INF/cake-config-<env>.yaml} or
 * {@code META-INF/cake-config-<env>.yml}. The environment file is applied
 * <em>after</em> the main file, so its keys override the main file's.</p>
 *
 * <p>The environment file's type always follows the main file's type. A
 * {@code cake-config.properties} main combined with a
 * {@code cake-config-dev.yaml} environment file will not load the yaml file:
 * the two files of a layer are always parsed by the same parser.</p>
 *
 * <h2>Lookup order</h2>
 * <p>Each candidate is first looked up on the filesystem relative to the
 * process working directory (taken from the {@code user.dir} system property),
 * then on the classpath via the thread context class loader (falling back to
 * this class's loader). The first hit is used. Both lookups return a
 * {@link URL}, so files inside jars are handled uniformly with filesystem
 * files.</p>
 *
 * <h2>YAML flattening</h2>
 * <p>A parsed YAML document is flattened into dotted keys before being applied
 * to the tree, so the tree remains a String-only structure:</p>
 * <ul>
 *   <li>mapping → recurse with {@code prefix + key + "."};</li>
 *   <li>list of scalars → one property, values joined with {@code ","} (so
 *       {@code mapping: [existed, created, updatable]} becomes
 *       {@code mapping=existed,created,updatable});</li>
 *   <li>list containing maps or nested lists → recurse with
 *       {@code prefix + "." + index + "."};</li>
 *   <li>scalar → {@code prefix=value.toString()};</li>
 *   <li>{@code null} (YAML {@code key:}) → {@code prefix=""} (present but
 *       empty).</li>
 * </ul>
 * <p>YAML parsing requires SnakeYAML ({@code org.yaml:snakeyaml}) on the
 * classpath. If a {@code .yaml}/{@code .yml} file is selected and SnakeYAML is
 * absent, a {@link IllegalStateException} is thrown with an actionable message
 * rather than silently skipping the file.</p>
 *
 * <h2>System properties level</h2>
 * <p>Only system properties whose name contains a dot are copied into the
 * tree. This filters out JVM-internal keys ({@code java.version},
 * {@code user.home}, …) that would otherwise pollute the configuration. A
 * {@code -D} with no value is stored as the empty string.</p>
 *
 * <h2>Usage</h2>
 * <pre>{@code
 * ConfigHandle handle = new ConfigHandle();
 * Configuration conf = handle.configuration(c -> {
 *     c.addConfig("cake.web.config", new CakeWebConfig());   // defaults
 * });
 *
 * CakeWebConfig web = conf.retrieveConfig("cake.web.config", new CakeWebConfig());
 * }</pre>
 *
 * <h2>Thread safety</h2>
 * <p>Instances are stateless after construction and safe to share. The
 * resulting {@link Configuration} is meant to be read after the constructor
 * returns.</p>
 *
 * @since 0.0.45
 * @see Configuration
 * @see Configuration.ConfigSource
 */
public class ConfigHandle {

    /** System property / environment variable naming the active environment. */
    public static final String ENV_VAR = "CAKE_FRAMEWORK_ENVIRONMENT";

    /** Directory, relative to the filesystem working directory or the classpath root, holding config files. */
    public static final String BASE_DIR = "META-INF";

    /** Base name shared by all configuration files. */
    public static final String BASE_NAME = "cake-config";

    /**
     * Main file names, in tie-break order: earlier entries win when two main
     * files share the same last-modified timestamp.
     */
    private static final List<String> MAIN_NAMES = List.of(
            BASE_NAME + ".properties",
            BASE_NAME + ".yaml",
            BASE_NAME + ".yml");

    // ------------------------------------------------------------------ sources

    /**
     * Reads the file level: the newest main file, then the environment file of
     * the same type (if an environment is defined and that file exists). The
     * environment file overrides the main file.
     */
    private static final ConfigSource fileSource = config -> {
        Optional<URL> main = chooseMainFile();
        if (main.isEmpty()) {
            return;
        }
        Optional<String> env = environmentName();
        Optional<URL> envFile = env.flatMap(e -> chooseEnvFile(main.get(), e));

        if (isProperties(main.get())) {
            applyPropertiesFile(config, main.get());
            envFile.ifPresent(u -> applyPropertiesFile(config, u));
        } else {
            applyYamlFile(config, main.get());
            envFile.ifPresent(u -> applyYamlFile(config, u));
        }
    };

    private static final java.util.Set<String> JVM_PROPERTY_PREFIXES = java.util.Set.of(
            "java.", "sun.", "jdk.", "os.", "user.", "file.", "path.", "line.", "native.", "stderr.", "stdout.");

    /**
     * Reads the {@code -D} level: every non-JVM system property whose name contains a
     * dot. Missing values are stored as {@code ""}.
     */
    private static final ConfigSource systemProperties = config -> {
        Properties p = new Properties();
        Properties sys = System.getProperties();
        for (String name : sys.stringPropertyNames()) {
            if (!name.contains(".") || isJvmProperty(name)) {
                continue;
            }
            p.setProperty(name, sys.getProperty(name, ""));
        }
        config.applyProperties(p);
    };

    private static boolean isJvmProperty(String name) {
        for (String prefix : JVM_PROPERTY_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    // --------------------------------------------------------------- private constructor to avoid intanciation

    private ConfigHandle() {
        // Not necessary
    }

    // --------------------------------------------------------------- public API

    /**
     * Builds the layered configuration.
     *
     * @param defaultConf the code-level defaults source; applied first, so it
     *                    has the lowest precedence; must not be {@code null}
     * @return a populated {@link Configuration}
     * @throws NullPointerException if {@code defaultConf} is {@code null}
     */
    public static Configuration configuration(ConfigSource defaultConf) {
        return new Configuration(defaultConf, fileSource, systemProperties);
    }

    // ----------------------------------------------------------- environment

    /**
     * Resolves the active environment name. The system property
     * {@value #ENV_VAR} takes precedence over the process environment variable
     * of the same name. Blank values are treated as unset.
     *
     * @return the trimmed environment name, or empty when none is defined
     */
    static Optional<String> environmentName() {
        String value = System.getProperty(ENV_VAR);
        if (value == null || value.isBlank()) {
            value = System.getenv(ENV_VAR);
        }
        return (value == null || value.isBlank())
                ? Optional.empty()
                : Optional.of(value.trim());
    }

    // ------------------------------------------------------------ file lookup

    /**
     * Finds the newest main file among the {@link #MAIN_NAMES} candidates.
     * Ties on last-modified time are broken by the candidate order.
     */
    private static Optional<URL> chooseMainFile() {
        List<URL> found = new ArrayList<>();
        for (String name : MAIN_NAMES) {
            locate(BASE_DIR + "/" + name).ifPresent(found::add);
        }
        if (found.isEmpty()) {
            return Optional.empty();
        }
        return found.stream()
                .max(Comparator
                        .comparingLong(ConfigHandle::lastModified)
                        .thenComparing(u -> -MAIN_NAMES.indexOf(fileName(u))));
    }

    /**
     * Picks the environment file matching the main file's type
     * ({@code .properties} or {@code .yaml/.yml}) for the given environment.
     */
    private static Optional<URL> chooseEnvFile(URL main, String env) {
        String name = fileName(main);
        String envName;
        if (name.endsWith(".properties")) {
            envName = BASE_NAME + "-" + env + ".properties";
        } else if (name.endsWith(".yaml")) {
            envName = BASE_NAME + "-" + env + ".yaml";
        } else {
            envName = BASE_NAME + "-" + env + ".yml";
        }
        return locate(BASE_DIR + "/" + envName);
    }

    /**
     * Resolves {@code relativePath} (e.g. {@code META-INF/cake-config.properties})
     * to a URL. The filesystem is checked first, relative to the process
     * working directory; then the classpath, via the thread context class
     * loader and, if that fails, this class's loader.
     *
     * @param relativePath forward-slash-separated path
     * @return a URL for the first hit, or empty when not found anywhere
     */
    private static Optional<URL> locate(String relativePath) {
        // 1. Filesystem, relative to the real working directory.
        String userDir = System.getProperty("user.dir");
        if (userDir != null && !userDir.isEmpty()) {
            Path fs = Paths.get(userDir, relativePath);
            if (Files.isReadable(fs)) {
                try {
                    return Optional.of(fs.toUri().toURL());
                } catch (IOException ignored) {
                    // fall through to classpath
                }
            }
        }

        // 2. Classpath.
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        if (cl == null) {
            cl = ConfigHandle.class.getClassLoader();
        }
        URL url = cl == null ? null : cl.getResource(relativePath);
        if (url == null) {
            url = ConfigHandle.class.getResource("/" + relativePath);
        }
        return Optional.ofNullable(url);
    }

    /**
     * Returns the last-modified timestamp of a URL, or {@code 0} when the
     * source does not expose one (e.g. some jar entries).
     */
    private static long lastModified(URL url) {
        try {
            URLConnection c = url.openConnection();
            c.setUseCaches(false);
            return c.getLastModified();
        } catch (IOException e) {
            return 0L;
        }
    }

    /** Last path segment of a URL, without query string. */
    private static String fileName(URL url) {
        String path = url.getPath();
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static boolean isProperties(URL url) {
        return fileName(url).endsWith(".properties");
    }

    // ------------------------------------------------------------- apply: props

    /** Loads a properties URL and applies every key to the tree. */
    private static void applyPropertiesFile(Configuration config, URL url) {
        Properties props = new Properties();
        try (InputStream in = url.openStream()) {
            props.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read properties file: " + url, e);
        }
        config.applyProperties(props);
    }

    // -------------------------------------------------------------- apply: yaml

    /** Parses a YAML URL, flattens it to dotted keys, and applies them. */
    private static void applyYamlFile(Configuration config, URL url) {
        Object parsed;
        try {
            parsed = parseYaml(url);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot parse yaml file: " + url, e);
        }
        Properties props = new Properties();
        flatten("", parsed, props);
        config.applyProperties(props);
    }

    /**
     * Parses a YAML URL with SnakeYAML, loaded reflectively so this class does
     * not require a compile-time dependency on it.
     *
     * @throws IllegalStateException when SnakeYAML is not on the classpath
     * @throws Exception             on any parse failure
     */
    private static Object parseYaml(URL url) throws Exception {
        try {
            Class<?> yamlClass = Class.forName("org.yaml.snakeyaml.Yaml");
            Object yaml = yamlClass.getDeclaredConstructor().newInstance();
            Method load = yamlClass.getMethod("load", Reader.class);
            try (Reader reader = new java.io.InputStreamReader(
                    url.openStream(), StandardCharsets.UTF_8)) {
                return load.invoke(yaml, reader);
            }
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(
                    "YAML configuration file found but SnakeYAML is not on the classpath: "
                            + url + ". Add org.yaml:snakeyaml, or use a .properties file.",
                    e);
        }
    }

    /**
     * Flattens a parsed YAML document into dotted-key properties.
     *
     * <ul>
     *   <li>Mapping → recurse with {@code prefix + key + "."}.</li>
     *   <li>List of scalars → one property with values joined by {@code ","}.</li>
     *   <li>List containing maps or nested lists → recurse with
     *       {@code prefix + "." + index + "."}.</li>
     *   <li>Scalar → {@code prefix=value.toString()}.</li>
     *   <li>{@code null} → {@code prefix=""}.</li>
     * </ul>
     *
     * @param prefix current dotted prefix (empty for the document root)
     * @param node   the parsed node (Map, List, scalar, or null)
     * @param props  the target properties
     */
    private static void flatten(String prefix, Object node, Properties props) {
        if (node == null) {
            if (!prefix.isEmpty()) {
                props.setProperty(prefix, "");
            }
            return;
        }
        if (node instanceof Map<?, ?> map) {
            if (map.isEmpty() && !prefix.isEmpty()) {
                props.setProperty(prefix, "");
            }
            for (Map.Entry<?, ?> e : map.entrySet()) {
                String key = String.valueOf(e.getKey());
                String next = prefix.isEmpty() ? key : prefix + "." + key;
                flatten(next, e.getValue(), props);
            }
            return;
        }
        if (node instanceof List<?> list) {
            boolean allScalars = list.stream()
                    .noneMatch(o -> o instanceof Map || o instanceof List);
            if (allScalars) {
                String joined = list.stream()
                        .map(o -> o == null ? "" : o.toString())
                        .reduce((a, b) -> a + "," + b)
                        .orElse("");
                if (!prefix.isEmpty()) {
                    props.setProperty(prefix, joined);
                }
            } else {
                for (int i = 0; i < list.size(); i++) {
                    flatten(prefix + "." + i, list.get(i), props);
                }
            }
            return;
        }
        if (!prefix.isEmpty()) {
            props.setProperty(prefix, node.toString());
        }
    }
}
