package io.jenkins.plugins.analysis.warnings.tasks;

import static edu.hm.hafner.analysis.assertions.Assertions.*;

import edu.hm.hafner.util.SerializableTest;
import io.jenkins.plugins.analysis.warnings.tasks.TaskScanner.CaseMode;
import io.jenkins.plugins.analysis.warnings.tasks.TaskScanner.MatcherMode;
import org.junit.jupiter.api.Test;
import org.junitpioneer.jupiter.Issue;

/**
 * Tests the class {@link AgentScanner}.
 *
 * @author Ullrich Hafner
 */
class AgentScannerTest extends SerializableTest<AgentScanner> {
    @Override
    protected AgentScanner createSerializable() {
        return createScanner("**/*");
    }

    private AgentScanner createScanner(final String includePattern) {
        return new AgentScanner(
                "high",
                "normal",
                "function",
                CaseMode.CASE_SENSITIVE,
                MatcherMode.STRING_MATCH,
                includePattern,
                "",
                "utf-8");
    }

    @Test
    void shouldReportInvalidPatternBeforeScanningFiles() {
        var scanner = new AgentScanner(
                ".*(TODO)(.*)",
                "TODO.*",
                "",
                CaseMode.CASE_SENSITIVE,
                MatcherMode.REGEXP_MATCH,
                "**/*",
                "",
                "utf-8");
        var report = scanner.invoke(getResourceAsFile("RAC.CharacterConsts-UTF8-BOM.pas")
                .getParent().toFile(), null);

        assertThat(report).hasSize(0);
        assertThat(report.getErrorMessages()).hasSize(1);
        assertThat(report.getErrorMessages().get(0)).contains("exactly two capturing groups", "TODO.*");
    }

    @Test
    @Issue("JENKINS-55350")
    void shouldReadDifferentUtf8Files() {
        readUtf8File("RAC.CharacterConsts-UTF8-BOM.pas");
        readUtf8File("RAC.CharacterConsts-UTF-8-NO-BOM.pas");
    }

    private void readUtf8File(final String fileName) {
        var path = getResourceAsFile(fileName);
        var report = createScanner(fileName).invoke(path.getParent().toFile(), null);

        assertThat(report).hasSize(2);
    }
}
