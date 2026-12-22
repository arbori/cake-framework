package cake.persistence.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class PersistenceConfigTest {

    @Test
    void addsValidPackagesInOrderWithoutDuplicates() {
        PersistenceConfig config = new PersistenceConfig();

        config.addPersistedPackage("com.example.unloaded.entity");
        config.addPersistedPackage("cake.persistence.entity");
        config.addPersistedPackage("com.example.unloaded.entity");

        assertEquals(
                List.of("com.example.unloaded.entity", "cake.persistence.entity"),
                config.getPersistedPackage()
        );
    }

    @Test
    void rejectsNullPackageName() {
        PersistenceConfig config = new PersistenceConfig();

        assertThrows(NullPointerException.class, () -> config.addPersistedPackage(null));
    }

    @Test
    void rejectsBlankAndInvalidPackageNames() {
        PersistenceConfig config = new PersistenceConfig();

        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage(""));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage("   "));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage(".com.example"));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage("com.example."));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage("com..example"));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage("com.123invalid"));
        assertThrows(IllegalArgumentException.class, () -> config.addPersistedPackage("com.class.entity"));
    }

    @Test
    void returnedPackageListIsUnmodifiable() {
        PersistenceConfig config = new PersistenceConfig();
        config.addPersistedPackage("com.example.entity");

        List<String> packages = config.getPersistedPackage();
        assertThrows(UnsupportedOperationException.class, () -> packages.add("com.other"));
    }
}
