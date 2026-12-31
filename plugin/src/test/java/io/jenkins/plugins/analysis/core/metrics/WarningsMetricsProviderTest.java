package io.jenkins.plugins.analysis.core.metrics;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;
import static org.mockito.Mockito.*;

import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.IssueBuilder;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.coverage.FileNode;
import edu.hm.hafner.coverage.Metric;
import edu.hm.hafner.coverage.PackageNode;
import edu.hm.hafner.coverage.Value;
import edu.hm.hafner.util.FilteredLog;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.AnalysisResult;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link WarningsMetricsProvider}.
 *
 * @author Ullrich Hafner
 */
class WarningsMetricsProviderTest {
    private static final String WORKSPACE = "/workspace/job";
    private static final String PATH = "src/main/java/A.java";

    @Test
    void shouldProvideWarningsAndErrors() {
        var provider = new WarningsMetricsProvider();

        assertThat(provider.getId()).isEqualTo("warnings");
        assertThat(provider.getDisplayName()).isEqualTo(Messages.Warnings_displayName());
        assertThat(provider.getProvidedMetrics()).containsExactlyInAnyOrder(Metric.WARNINGS, Metric.ERRORS);
    }

    @Test
    void shouldCreateEmptyTreeWithoutResults() {
        var tree = new WarningsMetricsProvider().createTree(createRun(), createLog());

        assertThat(tree.getAllFileNodes()).isEmpty();
    }

    @Test
    void shouldCountWarningsAndErrorsOfAllResults() {
        var first = new Report();
        first.add(createIssue(WORKSPACE, WORKSPACE + "/" + PATH, Severity.WARNING_HIGH));
        first.add(createIssue(WORKSPACE, PATH, Severity.ERROR));
        first.add(createIssue(WORKSPACE, "src/main/java/B.java", Severity.WARNING_LOW));
        var second = new Report();
        second.add(createIssue(WORKSPACE, "./src/main/java/A.java", Severity.WARNING_NORMAL));

        var tree = new WarningsMetricsProvider()
                .createTree(createRun(createAction(first), createAction(second)), createLog());

        assertThat(tree.getAllFileNodes())
                .extracting(FileNode::getRelativePath)
                .containsExactly(PATH, "src/main/java/B.java");
        assertThat(tree.getAllFileNodes()).first().satisfies(file -> {
            assertThat(file).hasName("A.java");
            assertThat(file.getValue(Metric.WARNINGS)).contains(new Value(Metric.WARNINGS, 2));
            assertThat(file.getValue(Metric.ERRORS)).contains(new Value(Metric.ERRORS, 1));
        });
        assertThat(tree.getAllFileNodes()).last().satisfies(file -> {
            assertThat(file.getValue(Metric.WARNINGS)).contains(new Value(Metric.WARNINGS, 1));
            assertThat(file.getValue(Metric.ERRORS)).isEmpty();
        });
    }

    @Test
    void shouldSkipIssuesWithoutFile() {
        var report = new Report();
        try (var builder = new IssueBuilder()) {
            report.add(builder.setMessage("No file").build());
        }

        var tree = new WarningsMetricsProvider().createTree(createRun(createAction(report)), createLog());

        assertThat(tree.getAllFileNodes()).isEmpty();
    }

    @Test
    void shouldKeepAbsolutePathsOutsideOfWorkspace() {
        var report = new Report();
        report.add(createIssue(WORKSPACE, "/other/A.java", Severity.WARNING_NORMAL));

        var tree = new WarningsMetricsProvider().createTree(createRun(createAction(report)), createLog());

        assertThat(tree.getAllFileNodes())
                .singleElement()
                .satisfies(file -> assertThat(file).hasRelativePath("/other/A.java"));
    }

    @Test
    void shouldAddFilesToTheirPackages() {
        var report = new Report();
        report.add(createIssue(WORKSPACE, PATH, Severity.WARNING_NORMAL, "-"));
        report.add(createIssue(WORKSPACE, PATH, Severity.WARNING_NORMAL, "edu.hm.hafner"));
        report.add(createIssue(WORKSPACE, PATH, Severity.WARNING_NORMAL, "other.package"));
        report.add(createIssue(WORKSPACE, "B.java", Severity.WARNING_NORMAL, "-"));

        var tree = new WarningsMetricsProvider().createTree(createRun(createAction(report)), createLog());

        assertThat(tree.getAllFileNodes()).hasSize(2);
        assertThat(tree.getAllFileNodes()).first().satisfies(file -> {
            assertThat(file).hasName("B.java");
            assertThat(file.getParent()).isSameAs(tree);
        });
        assertThat(tree.getAllFileNodes()).last().satisfies(file -> {
            assertThat(file).hasRelativePath(PATH);
            assertThat(file.getParent()).isInstanceOf(PackageNode.class).hasName("edu.hm.hafner");
        });
    }

    private Issue createIssue(final String path, final String fileName, final Severity severity) {
        return createIssue(path, fileName, severity, "-");
    }

    private Issue createIssue(
            final String path, final String fileName, final Severity severity, final String packageName) {
        try (var builder = new IssueBuilder()) {
            return builder.setPathName(path)
                    .setFileName(fileName)
                    .setSeverity(severity)
                    .setPackageName(packageName)
                    .build();
        }
    }

    private Run<?, ?> createRun(final ResultAction... actions) {
        Run<?, ?> run = mock(Run.class);
        when(run.getActions(ResultAction.class)).thenReturn(List.of(actions));
        return run;
    }

    private ResultAction createAction(final Report report) {
        var result = mock(AnalysisResult.class);
        when(result.getIssues()).thenReturn(report);
        var action = mock(ResultAction.class);
        when(action.getResult()).thenReturn(result);
        return action;
    }

    private FilteredLog createLog() {
        return new FilteredLog("Errors");
    }
}
