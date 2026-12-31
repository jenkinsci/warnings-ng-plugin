package io.jenkins.plugins.analysis.warnings.groovy;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import edu.hm.hafner.analysis.FileReaderFactory;
import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.util.SerializableTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test the class {@link DynamicLineParser}. Creates a new Pep8 parser in Groovy. All Pep8 test cases are reused.
 *
 * @author Ullrich Hafner
 */
class DynamicLineParserTest extends SerializableTest<DynamicLineParser> {
    private static final String FILE_NAME = "file-with-line-numbers.txt";

    @Override
    protected DynamicLineParser createSerializable() {
        return new DynamicLineParser("(.*):(\\d+):(\\d+): (\\D\\d*) (.*)", toString("pep8.groovy"));
    }

    @Override
    protected void assertThatRestoredInstanceEqualsOriginalInstance(
            final DynamicLineParser original, final DynamicLineParser restored) {
        assertThat(restored)
                .usingRecursiveComparison()
                .withEqualsForType((left, right) -> left.pattern().equals(right.pattern()), Pattern.class)
                .isEqualTo(original);
    }

    @Test
    void shouldParseAllIssues() {
        var parser = createSerializable();
        var factory = new FileReaderFactory(getResourceAsFile("pep8Test.txt"), StandardCharsets.UTF_8);

        assertThat(parser.accepts(factory)).isTrue();

        var report = parser.parse(factory);

        assertThat(report).hasSize(8);
        assertThat(report.getSizeOf(Severity.ERROR)).isZero();
        assertThat(report.getSizeOf(Severity.WARNING_HIGH)).isZero();
        assertThat(report.getSizeOf(Severity.WARNING_NORMAL)).isEqualTo(6);
        assertThat(report.getSizeOf(Severity.WARNING_LOW)).isEqualTo(2);

        assertThat(report.get(0))
                .hasFileName("optparse.py")
                .hasCategory("E401")
                .hasSeverity(Severity.WARNING_NORMAL)
                .hasMessage("multiple imports on one line")
                .hasDescription("")
                .hasPackageName("-")
                .hasLineStart(69)
                .hasLineEnd(69)
                .hasColumnStart(11)
                .hasColumnEnd(11);
    }

    @Test
    void shouldHandleEmptyFile(@TempDir final Path folder) throws IOException {
        var emptyFile = Files.createFile(folder.resolve("empty.txt"));

        var report = createSerializable().parse(new FileReaderFactory(emptyFile, StandardCharsets.UTF_8));

        assertThat(report).isEmpty();
    }

    @Test
    void shouldScanAllLinesAndAssignLineNumberAndFileName() {
        var parser = new DynamicLineParser(
                "^(.*)$",
                "return builder.setFileName(fileName).setLineStart(lineNumber).setMessage(matcher.group(1)).buildOptional()");
        var report = parser.parse(new FileReaderFactory(getResourceAsFile(FILE_NAME), StandardCharsets.UTF_8));

        assertThat(report).hasSize(3);
        for (int i = 0; i < 3; i++) {
            assertThat(report.get(i)).hasBaseName(FILE_NAME).hasLineStart(i + 1).hasMessage(String.valueOf(i + 1));
        }
    }
}
