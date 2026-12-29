package cake.core.configuration;

/** A configuration level. Applied in list order; later overrides earlier. */
public interface ConfigSource {
    void accept(Configuration conf);
}
