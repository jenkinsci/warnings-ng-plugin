package io.jenkins.plugins.analysis.core.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PropertyLinkTest {
    @Test
    void shouldDistinguishValuesWithTheSameHash() {
        assertThat("Aa".hashCode()).isEqualTo("BB".hashCode());
        var link = PropertyLink.encode("Aa");
        assertThat(PropertyLink.matches(link, "Aa")).isTrue();
        assertThat(PropertyLink.matches(link, "BB")).isFalse();
    }

    @Test
    void shouldSupportLegacyLinksAndSpecialCharacters() {
        assertThat(PropertyLink.matches("2112", "Aa")).isTrue();
        var value = "src/नमस्ते #?%.java";
        assertThat(PropertyLink.matches(PropertyLink.encode(value), value)).isTrue();
    }
}
