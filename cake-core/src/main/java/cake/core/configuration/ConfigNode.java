package cake.core.configuration;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A node in a configuration tree. Keys are dot-separated paths; leaves are
 * {@code String} values. Intermediate nodes are implicitly created and always
 * act as mappings. A node is one of three kinds:
 * <ul>
 *   <li><b>MAPPING</b> – has children, no own value;</li>
 *   <li><b>SCALAR</b> – has a {@code String} value, no children;</li>
 *   <li><b>UNSET</b> – key exists (explicit null) but has neither value nor children.</li>
 * </ul>
 *
 * <p>A node never mixes kinds. Attempting to turn a mapping into a scalar (or
 * vice-versa) throws {@link IllegalStateException}: this keeps the tree
 * well-formed when successive configuration levels are layered on top of each
 * other, and turns a structural conflict into a loud, early error instead of
 * a silent merge.</p>
 *
 * <p>The class is deliberately String-only. Type conversion is the concern of
 * the consumer that reads the tree (see {@code Conversion}). This keeps the
 * tree format-agnostic: properties and YAML both arrive here as Strings, so
 * the same key from either source produces identical trees.</p>
 *
 * <p>Children are held in a {@link LinkedHashMap} to preserve insertion order
 * (useful for diagnostics and for round-tripping to a document format).
 * Reads return unmodifiable views.</p>
 *
 * <p>Not thread-safe. Instances are meant to be populated during startup and
 * then read-only.</p>
 *
 * @since 1.0.0
 */
final class ConfigNode {

    /** Root has no value and no parent; children are always present. */
    private final Map<String, ConfigNode> children = new LinkedHashMap<>();

    /** Present iff this node is a SCALAR. Empty string is a valid value. */
    private String value;

    /** True iff this node has been explicitly set to "no value" (YAML null). */
    private boolean explicitNull;

    // ------------------------------------------------------------------ put

    /**
     * Stores {@code value} at {@code dottedPath}, creating intermediate
     * mapping nodes as needed.
     *
     * @throws IllegalArgumentException if the path is null, empty, or contains
     *                                  an empty segment (e.g. {@code "a..b"})
     * @throws IllegalStateException    if the path conflicts with the existing
     *                                  shape of the tree (a segment is already a
     *                                  scalar, or the leaf is already a mapping)
     */
    void put(String dottedPath, String value) {
        if (value == null) {
            putNull(dottedPath);
            return;
        }
        ConfigNode leaf = nodeAt(dottedPath, Kind.SCALAR);
        leaf.value = value;
        leaf.explicitNull = false;
    }

    /**
     * Marks {@code dottedPath} as explicitly having no value. The key is
     * considered present ({@link #contains} returns true) but {@link #get}
     * returns {@link Optional#empty()}. Mirrors YAML's {@code key:}.
     */
    void putNull(String dottedPath) {
        ConfigNode leaf = nodeAt(dottedPath, Kind.UNSET);
        leaf.value = null;
        leaf.explicitNull = true;
    }

    // ------------------------------------------------------------------ get

    /**
     * Returns the raw String value at {@code dottedPath}, or empty if the path
     * is missing, is a mapping, or was set to explicit null.
     */
    Optional<String> get(String dottedPath) {
        ConfigNode n = find(dottedPath);
        if (n == null || n.value == null) {
            return Optional.empty();
        }
        return Optional.of(n.value);
    }

    /**
     * True iff a node exists at {@code dottedPath}, including nodes that were
     * set to explicit null. Use this to distinguish "the level set the key to
     * null" from "the level did not touch the key".
     */
    boolean contains(String dottedPath) {
        return find(dottedPath) != null;
    }

    /**
     * Returns the direct children of the node at {@code dottedPath}.
     * Empty if the node is missing or not a mapping.
     */
    Map<String, ConfigNode> getChildren(String dottedPath) {
        ConfigNode n = dottedPath.isEmpty() ? this : find(dottedPath);
        if (n == null || n.value != null || n.explicitNull) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(n.children);
    }

    /** Returns the root's children. */
    Map<String, ConfigNode> getChildren() {
        return Collections.unmodifiableMap(children);
    }

    /**
     * Returns the node at {@code dottedPath}, or the root if {@code dottedPath}
     * is empty. Never returns null; returns an empty UNSET node when the path is
     * missing so consumers can read children unconditionally.
     */
    public ConfigNode getNode(String dottedPath) {
        ConfigNode n = find(dottedPath);
        return n != null ? n : new ConfigNode();
    }

    // ------------------------------------------------------------- predicates

    /** True iff this node holds a String value. */
    boolean isLeaf() {
        return value != null;
    }

    /** True iff this node has children (i.e. it is a mapping). */
    boolean isMapping() {
        return value == null && !explicitNull && !children.isEmpty();
    }

    /** True iff this node was explicitly set to null and has no children. */
    boolean isExplicitNull() {
        return explicitNull && value == null && children.isEmpty();
    }

    // -------------------------------------------------------------- internals

    private enum Kind { SCALAR, UNSET }

    private ConfigNode nodeAt(String dottedPath, Kind leafKind) {
        String[] parts = splitPath(dottedPath);

        ConfigNode current = this;
        for (int i = 0; i < parts.length - 1; i++) {
            String segment = parts[i];
            ConfigNode next = current.children.get(segment);
            if (next == null) {
                next = new ConfigNode();
                current.children.put(segment, next);
            } else if (next.value != null || next.explicitNull) {
                throw new IllegalStateException(
                        "Path segment '" + segment + "' of '" + dottedPath
                                + "' is a scalar; cannot descend into it");
            }
            current = next;
        }

        String leafName = parts[parts.length - 1];
        ConfigNode leaf = current.children.get(leafName);
        if (leaf == null) {
            leaf = new ConfigNode();
            current.children.put(leafName, leaf);
        } else {
            // A leaf that already holds children cannot become a scalar.
            if (!leaf.children.isEmpty()) {
                throw new IllegalStateException(
                        "Key '" + dottedPath + "' is a mapping; cannot set a scalar value");
            }
            // A SCALAR cannot be silently rewritten as UNSET and vice-versa,
            // but overwriting a SCALAR with a SCALAR (or UNSET with UNSET) is
            // exactly what layering needs, so allow it.
            if (leafKind == Kind.SCALAR && leaf.explicitNull) {
                // replacing explicit null with a value — allowed
            }
            if (leafKind == Kind.UNSET && leaf.value != null) {
                throw new IllegalStateException(
                        "Key '" + dottedPath + "' is a scalar; cannot replace with null");
            }
        }
        return leaf;
    }

    private ConfigNode find(String dottedPath) {
        if (dottedPath == null || dottedPath.isEmpty()) {
            return this;
        }
        ConfigNode current = this;
        for (String segment : splitPath(dottedPath)) {
            if (current.value != null || current.explicitNull) {
                return null; // cannot descend through a scalar
            }
            current = current.children.get(segment);
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    private static String[] splitPath(String dottedPath) {
        if (dottedPath == null || dottedPath.isEmpty()) {
            throw new IllegalArgumentException("Path must not be null or empty");
        }
        String[] parts = dottedPath.split("\\.", -1);
        for (String p : parts) {
            if (p.isEmpty()) {
                throw new IllegalArgumentException(
                        "Path must not contain empty segments: '" + dottedPath + "'");
            }
        }
        return parts;
    }
}