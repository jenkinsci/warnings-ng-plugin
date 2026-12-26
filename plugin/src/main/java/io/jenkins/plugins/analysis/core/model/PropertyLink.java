package io.jenkins.plugins.analysis.core.model;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Encodes property values for detail links while supporting links from older builds. */
final class PropertyLink {
    private PropertyLink() {}

    static String encode(final String value) {
        return "~" + Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    static boolean matches(final String link, final String value) {
        if (link.startsWith("~")) {
            return encode(value).equals(link);
        }
        return String.valueOf(value.hashCode()).equals(link);
    }
}
