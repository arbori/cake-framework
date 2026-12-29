package cake.core.configuration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ConfigNodeTest {

    private ConfigNode root;

    @BeforeEach
    void setUp() {
        root = new ConfigNode();
    }

    // ============================================================== put / get

    @Nested
    @DisplayName("put / get")
    class PutAndGet {

        @Test
        @DisplayName("stores and retrieves a single-segment value")
        void singleSegment() {
            root.put("host", "localhost");
            assertEquals(Optional.of("localhost"), root.get("host"));
        }

        @Test
        @DisplayName("stores and retrieves a deeply nested value")
        void deeplyNested() {
            root.put("cake.persistence.concrete.datasource", "jdbc:h2:mem");
            assertEquals(Optional.of("jdbc:h2:mem"),
                    root.get("cake.persistence.concrete.datasource"));
        }

        @Test
        @DisplayName("empty string is a valid, present value")
        void emptyStringIsPresent() {
            root.put("cake.web.config.context_path", "");
            assertTrue(root.contains("cake.web.config.context_path"));
            assertEquals(Optional.of(""),
                    root.get("cake.web.config.context_path"));
        }

        @Test
        @DisplayName("sibling branches are independent")
        void siblingBranches() {
            root.put("cake.persistence.url", "jdbc:h2:mem");
            root.put("cake.persistence.user", "sa");
            assertEquals(Optional.of("jdbc:h2:mem"), root.get("cake.persistence.url"));
            assertEquals(Optional.of("sa"), root.get("cake.persistence.user"));
        }

        @Test
        @DisplayName("later put at the same path overwrites (configuration layering)")
        void overwriteExisting() {
            root.put("cake.persistence.url", "from-code");
            root.put("cake.persistence.url", "from-file");
            root.put("cake.persistence.url", "from-vm");
            assertEquals(Optional.of("from-vm"),
                    root.get("cake.persistence.url"));
        }

        @Test
        @DisplayName("a value can be stored at an intermediate and a deeper path")
        void intermediateAndDeepValues() {
            root.put("cake", "cake-value");
            root.put("cake.persistence", "persistence-value");
            assertEquals(Optional.of("cake-value"), root.get("cake"));
            assertEquals(Optional.of("persistence-value"), root.get("cake.persistence"));
        }

        @Test
        @DisplayName("putNull marks the key present but yields no value")
        void putNull() {
            root.putNull("cake.web.config.base_package");
            assertTrue(root.contains("cake.web.config.base_package"));
            assertFalse(root.get("cake.web.config.base_package").isPresent());
        }

        @Test
        @DisplayName("putNull on a fresh path creates intermediate mappings")
        void putNullCreatesIntermediates() {
            root.putNull("a.b.c");
            assertTrue(root.contains("a.b.c"));
            assertTrue(root.contains("a.b"));
            assertTrue(root.contains("a"));
            assertFalse(root.get("a.b.c").isPresent());
        }

        @Test
        @DisplayName("explicit null can later be overwritten by a value")
        void nullThenValue() {
            root.putNull("x");
            assertFalse(root.get("x").isPresent());
            root.put("x", "now-set");
            assertEquals(Optional.of("now-set"), root.get("x"));
        }
    }

    // ========================================================= structural errors

    @Nested
    @DisplayName("structural conflicts")
    class StructuralConflicts {

        @Test
        @DisplayName("cannot descend into a scalar")
        void cannotDescendThroughScalar() {
            root.put("a", "value");
            assertThrows(IllegalStateException.class,
                    () -> root.put("a.b", "other"));
        }

        @Test
        @DisplayName("cannot turn a mapping into a scalar")
        void cannotReplaceMappingWithScalar() {
            root.put("a.b", "value"); // 'a' is a mapping
            assertThrows(IllegalStateException.class,
                    () -> root.put("a", "scalar"));
        }

        @Test
        @DisplayName("cannot replace a scalar with explicit null")
        void cannotReplaceScalarWithNull() {
            root.put("a", "value");
            assertThrows(IllegalStateException.class,
                    () -> root.putNull("a"));
        }

        @Test
        @DisplayName("rejects null or empty paths")
        void rejectsInvalidPaths() {
            assertThrows(IllegalArgumentException.class, () -> root.put(null, "v"));
            assertThrows(IllegalArgumentException.class, () -> root.put("", "v"));
        }

        @Test
        @DisplayName("rejects paths with empty segments")
        void rejectsEmptySegments() {
            assertThrows(IllegalArgumentException.class, () -> root.put("a..b", "v"));
            assertThrows(IllegalArgumentException.class, () -> root.put(".a", "v"));
            assertThrows(IllegalArgumentException.class, () -> root.put("a.", "v"));
        }
    }

    // ============================================================ get on missing

    @Nested
    @DisplayName("get on missing paths")
    class MissingPaths {

        @Test
        @DisplayName("returns empty when the path does not exist")
        void missingPath() {
            assertEquals(Optional.empty(), root.get("does.not.exist"));
            assertFalse(root.contains("does.not.exist"));
        }

        @Test
        @DisplayName("returns empty when an intermediate segment is missing")
        void missingIntermediate() {
            root.put("cake.persistence.url", "value");
            assertEquals(Optional.empty(), root.get("cake.other.url"));
            assertFalse(root.contains("cake.other.url"));
        }

        @Test
        @DisplayName("returns empty for a mapping node (no own value)")
        void mappingHasNoValue() {
            root.put("cake.persistence.url", "value");
            assertEquals(Optional.empty(), root.get("cake.persistence"));
            assertTrue(root.contains("cake.persistence"));
        }

        @Test
        @DisplayName("returns empty when descending through a scalar")
        void descendThroughScalarOnGet() {
            root.put("a", "value");
            assertEquals(Optional.empty(), root.get("a.b.c"));
            assertFalse(root.contains("a.b.c"));
        }
    }

    // ================================================================ getChildren

    @Nested
    @DisplayName("getChildren")
    class GetChildren {

        @Test
        @DisplayName("fresh node has no children")
        void freshNode() {
            assertTrue(root.getChildren().isEmpty());
        }

        @Test
        @DisplayName("direct children of root after put")
        void directChildren() {
            root.put("cake.persistence.url", "value");
            Map<String, ConfigNode> children = root.getChildren();
            assertEquals(1, children.size());
            assertTrue(children.containsKey("cake"));
        }

        @Test
        @DisplayName("children of a subtree by path")
        void subtreeChildren() {
            root.put("cake.persistence.url", "value");
            root.put("cake.persistence.user", "sa");
            Map<String, ConfigNode> children = root.getChildren("cake.persistence");
            assertEquals(2, children.size());
            assertTrue(children.containsKey("url"));
            assertTrue(children.containsKey("user"));
        }

        @Test
        @DisplayName("getChildren on a scalar returns empty")
        void childrenOfScalar() {
            root.put("a", "value");
            assertTrue(root.getChildren("a").isEmpty());
        }

        @Test
        @DisplayName("getChildren on a missing path returns empty")
        void childrenOfMissing() {
            assertTrue(root.getChildren("no.such.path").isEmpty());
        }

        @Test
        @DisplayName("returned map is unmodifiable")
        void immutableChildren() {
            root.put("cake.persistence.url", "value");
            Map<String, ConfigNode> children = root.getChildren("cake");
            assertThrows(UnsupportedOperationException.class,
                    () -> children.put("other", new ConfigNode()));
        }
    }

    // ================================================================ predicates

    @Nested
    @DisplayName("predicates")
    class Predicates {

        @Test
        @DisplayName("fresh node is neither leaf nor mapping")
        void freshNode() {
            assertFalse(root.isLeaf());
            assertFalse(root.isMapping());
            assertFalse(root.isExplicitNull());
        }

        @Test
        @DisplayName("node with a value is a leaf and not a mapping")
        void scalarNode() {
            root.put("cake", "value");
            ConfigNode cake = root.getChildren().get("cake");
            assertTrue(cake.isLeaf());
            assertFalse(cake.isMapping());
            assertFalse(cake.isExplicitNull());
        }

        @Test
        @DisplayName("intermediate node is a mapping, not a leaf")
        void mappingNode() {
            root.put("cake.persistence.url", "value");
            ConfigNode cake = root.getChildren().get("cake");
            assertFalse(cake.isLeaf());
            assertTrue(cake.isMapping());
            assertFalse(cake.isExplicitNull());
        }

        @Test
        @DisplayName("explicit null node is distinguishable from a fresh node")
        void explicitNullNode() {
            root.putNull("cake");
            ConfigNode cake = root.getChildren().get("cake");
            assertFalse(cake.isLeaf());
            assertFalse(cake.isMapping());
            assertTrue(cake.isExplicitNull());
        }

        @Test
        @DisplayName("empty string node is a leaf")
        void emptyStringNode() {
            root.put("cake", "");
            ConfigNode cake = root.getChildren().get("cake");
            assertTrue(cake.isLeaf());
        }
    }

    // ================================================================= layering

    @Nested
    @DisplayName("configuration layering scenarios")
    class Layering {

        @Test
        @DisplayName("code -> file -> vm: last writer wins, unrelated keys survive")
        void threeLayerOverride() {
            // Layer 1: defaults from code
            root.put("cake.web.config.port", "8080");
            root.put("cake.web.config.context_path", "");
            root.put("cake.persistence.config.mapping", "existed,created,updatable");

            // Layer 2: file overrides port and mapping
            root.put("cake.web.config.port", "9090");
            root.put("cake.persistence.config.mapping", "existed,created");

            // Layer 3: -D overrides port
            root.put("cake.web.config.port", "7070");

            assertEquals(Optional.of("7070"),
                    root.get("cake.web.config.port"));
            assertEquals(Optional.of(""),
                    root.get("cake.web.config.context_path"));
            assertEquals(Optional.of("existed,created"),
                    root.get("cake.persistence.config.mapping"));
        }

        @Test
        @DisplayName("a file may add a branch not present in code")
        void fileAddsBranch() {
            root.put("cake.web.config.port", "8080");
            root.put("cake.persistence.config.mapping", "existed");
            assertEquals(Optional.of("existed"),
                    root.get("cake.persistence.config.mapping"));
        }

        @Test
        @DisplayName("a file may set a value the code left as explicit null")
        void fileReplacesNull() {
            root.putNull("cake.web.config.base_package");
            root.put("cake.web.config.base_package", "com.example");
            assertEquals(Optional.of("com.example"),
                    root.get("cake.web.config.base_package"));
        }
    }
}