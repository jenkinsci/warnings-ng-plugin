package io.jenkins.plugins.analysis.core.util;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;
import static org.mockito.Mockito.*;

import edu.hm.hafner.analysis.IssueBuilder;
import hudson.FilePath;
import hudson.model.Run;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AffectedFilesResolverTest {
    @Test
    void shouldReadLegacySourceThroughBuildFolder(@TempDir final Path directory) throws Exception {
        Run<?, ?> build = mock(Run.class);
        when(build.getRootDir()).thenReturn(directory.toFile());
        var name = "src/Prüfung.java";
        var issue = new IssueBuilder().setFileName(name).build();
        var source = directory.resolve("Prüfung.java");
        var encoding = StandardCharsets.ISO_8859_1;
        var content = "// Größe";
        Files.writeString(source, content, encoding);
        var folder = Files.createDirectory(directory.resolve("files-with-issues"));
        var archive = folder.resolve(Integer.toHexString(name.hashCode()) + ".tmp.zip");
        new FilePath(source.toFile()).zip(new FilePath(archive.toFile()));

        try (var reader = new BuildFolderFacade().readFile(build, issue, encoding)) {
            assertThat(IOUtils.toString(reader)).isEqualTo(content);
        }
        Files.delete(archive);
    }

    @Test
    void shouldReadLegacySourceArchiveAndReleaseItOnClose(@TempDir final Path directory) throws Exception {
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
    void shouldReportMissingArchive(@TempDir final Path directory) {
        assertThatIOException()
                .isThrownBy(() -> AffectedFilesResolver.openZipEntry(directory.resolve("missing.zip"), "Example.java"))
                .withMessageContaining("missing.zip");
    }

    @Test
    void shouldReportMissingSourceEntry(@TempDir final Path directory) throws Exception {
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
