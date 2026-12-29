package io.jenkins.plugins.analysis.core.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;

import hudson.FilePath;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AffectedFilesResolverTest {
    @TempDir
    private Path directory;

    @Test
    void shouldReadLegacySourceArchiveAndReleaseItOnClose() throws Exception {
        var source = directory.resolve("Example.java");
        Files.writeString(source, "class Example {}");
        var archive = directory.resolve("legacy.tmp.zip");
        new FilePath(source.toFile()).zip(new FilePath(archive.toFile()));

        try (var stream = AffectedFilesResolver.openZipEntry(archive, "Example.java")) {
            assertThat(new String(stream.readAllBytes(), StandardCharsets.UTF_8))
                    .isEqualTo("class Example {}");
        }
        Files.delete(archive);
    }

    @Test
    void shouldReportMissingArchiveAsFileNotFound() {
        assertThatIOException()
                .isThrownBy(() -> AffectedFilesResolver.openZipEntry(directory.resolve("missing.zip"), "Example.java"))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void shouldReportMissingSourceEntry() throws Exception {
        var source = directory.resolve("Example.java");
        Files.writeString(source, "class Example {}");
        var archive = directory.resolve("legacy.tmp.zip");
        new FilePath(source.toFile()).zip(new FilePath(archive.toFile()));

        assertThatIOException()
                .isThrownBy(() -> AffectedFilesResolver.openZipEntry(archive, "Missing.java"))
                .withMessageContaining("Missing.java");
        Files.delete(archive);
    }
}
