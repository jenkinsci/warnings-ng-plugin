package io.jenkins.plugins.analysis.core.model;

import static org.assertj.core.api.Assertions.*;

import edu.hm.hafner.util.FilteredLog;
import hudson.model.Run;
import io.jenkins.plugins.prism.CollectOptions;
import io.jenkins.plugins.prism.SourceCodeViewModel;
import io.jenkins.plugins.prism.SourceMarkerProvider;
import io.jenkins.plugins.prism.SourceStore;
import io.jenkins.plugins.util.IntegrationTestWithJenkinsPerSuite;
import java.io.IOException;
import java.util.List;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link WarningsMarkerProvider}.
 *
 * @author Ullrich Hafner
 */
class WarningsMarkerProviderITest extends IntegrationTestWithJenkinsPerSuite {
    private static final String FILE = "src/main/Foo.java";
    private static final String OTHER_FILE = "src/test/Foo.java";
    private static final String CLEAN_FILE = "src/main/Clean.java";
    private static final String TOOL = "data-marker-tool";
    private static final String PROVIDER = "data-marker-provider";

    @Test
    void shouldShowIssuesOfAllTools() throws IOException {
        var build = recordIssues("LAST_BUILD");

        var issues = createView(build, FILE);

        assertThat(issues.getElementsByClass("prism-marker"))
                .extracting(e -> e.attr("data-line-start"), e -> e.attr(TOOL), e -> e.attr(PROVIDER))
                .containsExactly(tuple("1", "first", "warnings"), tuple("2", "second", "warnings"));
        assertThat(issues.getElementsByClass("prism-marker__title").eachText())
                .containsExactly("First in main", "Second in main");
        assertThat(issues.getElementsByClass("prism-marker").eachAttr("id"))
                .allSatisfy(id -> assertThat(id).startsWith("warnings-issue-"));
        assertThat(createView(build, OTHER_FILE)
                        .getElementsByClass("prism-marker__title")
                        .eachText())
                .containsExactly("First in test");
    }

    @Test
    void shouldShowIssuesOfFilesOfOtherPlugins() throws IOException, InterruptedException {
        var job = createJob();
        var build = recordIssues(job, "NEVER");
        assertThat(SourceStore.of(build).find(FILE)).isEmpty();

        SourceStore.of(build)
                .collect(
                        build,
                        getWorkspace(job),
                        List.of(FILE, OTHER_FILE, CLEAN_FILE),
                        new CollectOptions.Builder("other", "id").build(),
                        new FilteredLog("Errors"));

        assertThat(createView(build, FILE)
                        .getElementsByClass("prism-marker__title")
                        .eachText())
                .containsExactly("First in main", "Second in main");
        assertThat(createView(build, CLEAN_FILE).getElementsByClass("prism-marker"))
                .isEmpty();
    }

    private Document createView(final Run<?, ?> build, final String path) throws IOException {
        var store = SourceStore.of(build);
        var file = store.find(path).orElseThrow();
        try (var reader = store.openReader(file)) {
            var view = new SourceCodeViewModel.Builder(build, path)
                    .withMarkersOfProviders(file)
                    .build(reader);
            assertThat(view)
                    .isInstanceOfSatisfying(
                            SourceCodeViewModel.class,
                            model -> assertThat(model.getMarkerProviders())
                                    .extracting(SourceMarkerProvider::getDisplayName)
                                    .isSubsetOf("Warnings"));
            return Jsoup.parse(((SourceCodeViewModel) view).getSourceCode());
        }
    }

    private Run<?, ?> recordIssues(final String retention) {
        return recordIssues(createJob(), retention);
    }

    private Run<?, ?> recordIssues(final WorkflowJob job, final String retention) {
        job.setDefinition(createPipelineScript("""
                node {
                    recordIssues sourceCodeRetention: 'RETENTION', tools: [
                        issues(pattern: 'first.json', id: 'first'),
                        issues(pattern: 'second.json', id: 'second')]
                }
                """.replace("RETENTION", retention)));
        return buildSuccessfully(job);
    }

    private WorkflowJob createJob() {
        var job = createPipeline();
        createFileInWorkspace(job, FILE, "class Foo {\n}\n");
        createFileInWorkspace(job, OTHER_FILE, "class Foo {\n}\n");
        createFileInWorkspace(job, CLEAN_FILE, "class Clean {\n}\n");
        createFileInWorkspace(
                job,
                "first.json",
                createReport(createIssue(FILE, 1, "First in main"), createIssue(OTHER_FILE, 1, "First in test")));
        createFileInWorkspace(job, "second.json", createReport(createIssue(FILE, 2, "Second in main")));
        return job;
    }

    private String createReport(final String... issues) {
        return "{\"issues\": [%s]}".formatted(String.join(",", issues));
    }

    private String createIssue(final String fileName, final int line, final String message) {
        return "{\"fileName\": \"%s\", \"lineStart\": %d, \"message\": \"%s\"}".formatted(fileName, line, message);
    }
}
