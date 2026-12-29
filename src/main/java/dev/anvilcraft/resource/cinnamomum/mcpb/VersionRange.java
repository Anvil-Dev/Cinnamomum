package dev.anvilcraft.resource.cinnamomum.mcpb;

import org.jspecify.annotations.Nullable;

/**
 * mcpb {@code support_version} 范围解析与匹配。
 *
 * <p>支持 {@code *}、区间 {@code [a,b]}/{@code (a,b)}/{@code [a,b)}/{@code (a,b]}、
 * 比较符 {@code >=}/{@code >}/{@code <=}/{@code <} 以及精确版本号。
 */
public final class VersionRange {
    public static final VersionRange ANY = new VersionRange(null, true, null, true);

    private final @Nullable ParsedVersion min;
    private final boolean includeMin;
    private final @Nullable ParsedVersion max;
    private final boolean includeMax;

    private VersionRange(
        @Nullable ParsedVersion min,
        boolean includeMin,
        @Nullable ParsedVersion max,
        boolean includeMax
    ) {
        this.min = min;
        this.includeMin = includeMin;
        this.max = max;
        this.includeMax = includeMax;
    }

    public static VersionRange parse(String rawRange) {
        String trimmed = rawRange.trim();
        if (trimmed.isEmpty() || trimmed.equals("*")) {
            return ANY;
        }
        if ((trimmed.startsWith("[") || trimmed.startsWith("("))
            && (trimmed.endsWith("]") || trimmed.endsWith(")"))) {
            boolean includeMin = trimmed.startsWith("[");
            boolean includeMax = trimmed.endsWith("]");
            String inner = trimmed.substring(1, trimmed.length() - 1);
            int commaIndex = inner.indexOf(',');
            if (commaIndex < 0) {
                ParsedVersion exact = ParsedVersion.parse(inner.trim());
                return new VersionRange(exact, includeMin, exact, includeMax);
            }
            String minPart = inner.substring(0, commaIndex).trim();
            String maxPart = inner.substring(commaIndex + 1).trim();
            ParsedVersion min = minPart.isEmpty() ? null : ParsedVersion.parse(minPart);
            ParsedVersion max = maxPart.isEmpty() ? null : ParsedVersion.parse(maxPart);
            return new VersionRange(min, includeMin, max, includeMax);
        }
        if (trimmed.startsWith(">=")) {
            return new VersionRange(ParsedVersion.parse(trimmed.substring(2).trim()), true, null, true);
        }
        if (trimmed.startsWith(">")) {
            return new VersionRange(ParsedVersion.parse(trimmed.substring(1).trim()), false, null, true);
        }
        if (trimmed.startsWith("<=")) {
            return new VersionRange(null, true, ParsedVersion.parse(trimmed.substring(2).trim()), true);
        }
        if (trimmed.startsWith("<")) {
            return new VersionRange(null, true, ParsedVersion.parse(trimmed.substring(1).trim()), false);
        }
        ParsedVersion exact = ParsedVersion.parse(trimmed);
        return new VersionRange(exact, true, exact, true);
    }

    public boolean contains(String version) {
        ParsedVersion candidate = ParsedVersion.parse(version);
        if (this.min != null) {
            int cmp = candidate.compareTo(this.min);
            if (cmp < 0 || (cmp == 0 && !this.includeMin)) {
                return false;
            }
        }
        if (this.max != null) {
            int cmp = candidate.compareTo(this.max);
            if (cmp > 0 || (cmp == 0 && !this.includeMax)) {
                return false;
            }
        }
        return true;
    }

    public static int compareVersions(String v1, String v2) {
        return ParsedVersion.parse(v1).compareTo(ParsedVersion.parse(v2));
    }

    private record ParsedVersion(int major, int minor, int patch, String qualifier) implements Comparable<ParsedVersion> {
        static ParsedVersion parse(String raw) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                return new ParsedVersion(0, 0, 0, "");
            }
            String numericPart = trimmed;
            String qualifier = "";
            int dashIndex = trimmed.indexOf('-');
            if (dashIndex >= 0) {
                numericPart = trimmed.substring(0, dashIndex);
                qualifier = trimmed.substring(dashIndex + 1);
            }
            String[] parts = numericPart.split("\\.");
            int major = parseSegment(parts, 0);
            int minor = parseSegment(parts, 1);
            int patch = parseSegment(parts, 2);
            return new ParsedVersion(major, minor, patch, qualifier);
        }

        private static int parseSegment(String[] parts, int index) {
            if (index >= parts.length || parts[index].isEmpty()) {
                return 0;
            }
            try {
                return Integer.parseInt(parts[index]);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }

        @Override
        public int compareTo(ParsedVersion other) {
            int majorCmp = Integer.compare(this.major, other.major);
            if (majorCmp != 0) {
                return majorCmp;
            }
            int minorCmp = Integer.compare(this.minor, other.minor);
            if (minorCmp != 0) {
                return minorCmp;
            }
            int patchCmp = Integer.compare(this.patch, other.patch);
            if (patchCmp != 0) {
                return patchCmp;
            }
            if (this.qualifier.equals(other.qualifier)) {
                return 0;
            }
            if (this.qualifier.isEmpty()) {
                return 1;
            }
            if (other.qualifier.isEmpty()) {
                return -1;
            }
            return this.qualifier.compareTo(other.qualifier);
        }
    }
}
