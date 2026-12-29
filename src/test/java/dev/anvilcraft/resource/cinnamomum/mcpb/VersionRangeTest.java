package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionRangeTest {
    @Test
    void matchesWildcardAndExactVersions() {
        assertTrue(VersionRange.parse("*").contains("26.1.2"));
        assertTrue(VersionRange.parse("*").contains("1.20.1"));
        assertTrue(VersionRange.parse("26.1.2").contains("26.1.2"));
        assertFalse(VersionRange.parse("26.1.2").contains("26.1.1"));
    }

    @Test
    void matchesComparisonOperators() {
        assertTrue(VersionRange.parse(">=1.21.1").contains("1.21.1"));
        assertTrue(VersionRange.parse(">=1.21.1").contains("26.1.2"));
        assertFalse(VersionRange.parse(">=1.21.1").contains("1.20.4"));

        assertFalse(VersionRange.parse(">1.21.1").contains("1.21.1"));
        assertTrue(VersionRange.parse(">1.21.1").contains("1.21.4"));

        assertTrue(VersionRange.parse("<=26.1.2").contains("26.1.2"));
        assertFalse(VersionRange.parse("<=26.1.2").contains("26.2"));

        assertFalse(VersionRange.parse("<26.1.2").contains("26.1.2"));
        assertTrue(VersionRange.parse("<26.1.2").contains("26.1.1"));
    }

    @Test
    void matchesIntervalSyntax() {
        VersionRange closed = VersionRange.parse("[1.21.0,26.1.2]");
        assertTrue(closed.contains("1.21.0"));
        assertTrue(closed.contains("26.1.2"));
        assertFalse(closed.contains("26.2"));

        VersionRange halfOpen = VersionRange.parse("[26.1,26.2)");
        assertTrue(halfOpen.contains("26.1"));
        assertTrue(halfOpen.contains("26.1.2"));
        assertFalse(halfOpen.contains("26.2"));

        VersionRange open = VersionRange.parse("(1.21.1,26.1.2)");
        assertFalse(open.contains("1.21.1"));
        assertFalse(open.contains("26.1.2"));
        assertTrue(open.contains("1.21.11"));

        VersionRange unboundedRight = VersionRange.parse("[26.1,)");
        assertTrue(unboundedRight.contains("26.1"));
        assertTrue(unboundedRight.contains("99.0"));
        assertFalse(unboundedRight.contains("1.21.11"));
    }

    @Test
    void catalogComparesKnownAndUnknownVersions() {
        McVersionCatalog catalog = new McVersionCatalog(List.of("26.2", "26.1.2", "26.1", "1.21.11", "1.21.1"));
        assertTrue(catalog.compareMc("26.1.2", "1.21.1", false) > 0);
        assertTrue(catalog.compareMc("26.1.2", "1.21.1", true) < 0);
        assertEquals(0, catalog.compareMc("26.1.2", "26.1.2", false));
        assertTrue(catalog.compareMc("27.0", "26.2", false) > 0);
        assertTrue(catalog.compareMc("26.1-snapshot-1", "26.1", false) < 0);
    }
}
