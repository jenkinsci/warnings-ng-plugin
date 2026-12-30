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
 * Tests the class {@link DynamicDocumentParser}. Creates a new Eclipse parser in Groovy. All Eclipse test cases are
 * reused.
 *
 * @author Ullrich Hafner
 */
class DynamicDocumentParserTest extends SerializableTest<DynamicDocumentParser> {
    private static final String ANT_ECLIPSE_WARNING_PATTERN =
            "(?:\\[?(?:INFO|WARNING|ERROR)\\]?.*)?" // Ignore the leading type (output embedded in output)
                    + "\\[?(INFO|WARNING|ERROR)\\]?" // group 1 'type': INFO, WARNING or ERROR in optional []
                    + "\\s*(?:in)?" // optional "in"
                    + "\\s*(.*)" // group 2 'filename'
                    + "(?:\\(at line\\s*(\\d+)\\)|" // either group 3 'lineNumber': at line dd
                    + ":\\[(\\d+)).*" // or group 4 'rowNumber': e.g., :[row,col] - col ignored
                    + "(?:\\r?\\n[^\\^\\n]*)+?" // 1+ ignored lines (no column pointer) eg source excerpt
                    + "\\r?\\n.*\\t([^\\^]*)" // newline then group 5 (indent for column pointers)
                    + "([\\^]+).*" // group 6 column pointers (^^^^^)
                    + "\\r?\\n(?:\\s*\\[.*\\]\\s*)?" // newline then optional ignored text in [] (eg [javac])
                    + "(.*)"; // group 7 'message'

    @Override
    protected DynamicDocumentParser createSerializable() {
        return new DynamicDocumentParser(ANT_ECLIPSE_WARNING_PATTERN, toString("eclipse.groovy"));
    }

    @Override
    protected void assertThatRestoredInstanceEqualsOriginalInstance(
            final DynamicDocumentParser original, final DynamicDocumentParser restored) {
        assertThat(restored)
                .usingRecursiveComparison()
                .withEqualsForType((left, right) -> left.pattern().equals(right.pattern()), Pattern.class)
                .isEqualTo(original);
    }

    @Test
    void shouldParseAllIssues() {
        var parser = createSerializable();
        var factory = new FileReaderFactory(getResourceAsFile("eclipse.txt"), StandardCharsets.UTF_8);

        assertThat(parser.accepts(factory)).isTrue();

        var report = parser.parse(factory);

        assertThat(report).hasSize(8);
        assertThat(report.get(0))
                .hasSeverity(Severity.WARNING_NORMAL)
                .hasLineStart(3)
                .hasLineEnd(3)
                .hasMessage(
                        "The serializable class AttributeException does not declare a static final serialVersionUID field of type long")
                .hasFileName("C:/Desenvolvimento/Java/jfg/src/jfg/AttributeException.java");
    }

    @Test
    void shouldHandleEmptyFile(@TempDir final Path folder) throws IOException {
        var emptyFile = Files.createFile(folder.resolve("empty.txt"));

        var report = createSerializable().parse(new FileReaderFactory(emptyFile, StandardCharsets.UTF_8));

        assertThat(report).isEmpty();
    }
}
