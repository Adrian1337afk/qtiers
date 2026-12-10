package dev.qtiers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UpdateCheckTest {
    @Test
    void comparesVersions() {
        assertTrue(UpdateCheck.isNewer("1.6.6", "1.6.5"));
        assertTrue(UpdateCheck.isNewer("1.6.10", "1.6.9"));
        assertTrue(UpdateCheck.isNewer("1.7", "1.6.5"));
        assertFalse(UpdateCheck.isNewer("1.6.5", "1.6.5"));
        assertFalse(UpdateCheck.isNewer("1.6.5", "1.6.5+26.4"));
        assertFalse(UpdateCheck.isNewer("1.6.4", "1.6.5"));
    }
}
