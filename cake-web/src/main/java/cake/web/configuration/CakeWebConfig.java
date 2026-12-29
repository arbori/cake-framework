package cake.web.configuration;

import cake.core.configuration.ConfigurationClass;

/**
 * Configuration object for the embedded web server.
 *
 * <p>Tree path: {@code cake.web.server}. Field {@code port} lives at
 * {@code cake.web.server.port}, and so on.</p>
 *
 * @since 0.0.45
 */
public class CakeWebConfig implements ConfigurationClass {

    /** Tree path for this configuration object. */
    public static String baseKey() {
        return "cake.web.server";
    }

    private int port = 8080;
    private String contextPath = "";
    private String baseDir = System.getProperty("java.io.tmpdir");
    private String basePackage = "";

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public String getContextPath() { return contextPath; }
    public void setContextPath(String contextPath) { this.contextPath = contextPath; }

    public String getBaseDir() { return baseDir; }
    public void setBaseDir(String baseDir) { this.baseDir = baseDir; }

    public String getBasePackage() { return basePackage; }
    public void setBasePackage(String basePackage) { this.basePackage = basePackage; }
}