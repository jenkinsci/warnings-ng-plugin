package io.jenkins.plugins.analysis.warnings.steps;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.model.User;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import io.jenkins.plugins.analysis.warnings.CheckStyle;
import io.jenkins.plugins.analysis.warnings.Eclipse;
import java.io.IOException;
import java.util.Map;
import jenkins.model.Jenkins;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule.WebClient;
import org.jvnet.hudson.test.MockAuthorizationStrategy;
import org.xml.sax.SAXException;

/**
 * Verifies that the job page has no trend charts of the static analysis results if the new job page and the new build
 * page are on: the Trends tab of the metrics-aggregation plugin shows these trends.
 */
class TrendChartsOnNewPagesITest extends IntegrationTestWithJenkinsPerSuite {
    private static final String ECLIPSE_LOG = "eclipse.txt";
    private static final String CHECKSTYLE_XML = "checkstyle.xml";
    private static final String TREND_CHART = ".echarts-trend";

    @Test
    void shouldHideTrendChartsWithNewJobAndBuildPages() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();

        assertThat(getJobPage(project, "true", "true").querySelectorAll(TREND_CHART))
                .isEmpty();
    }

    @Test
    void shouldShowTrendChartsWithNewJobPageOnly() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();

        assertThat(getJobPage(project, "true", "false").querySelectorAll(TREND_CHART))
                .hasSize(3);
    }

    @Test
    void shouldShowTrendChartsOnClassicPages() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();

        assertThat(getJobPage(project, "false", "false").querySelectorAll(TREND_CHART))
                .hasSize(3);
    }

    private FreeStyleProject createProjectWithTwoBuilds() {
        var project = createFreeStyleProjectWithWorkspaceFilesWithSuffix(ECLIPSE_LOG, CHECKSTYLE_XML);
        enableWarnings(project, configurePattern(new Eclipse()), configurePattern(new CheckStyle()));

        buildWithResult(project, Result.SUCCESS);
        buildWithResult(project, Result.SUCCESS);

        return project;
    }

    private HtmlPage getJobPage(final FreeStyleProject project, final String newJobPage, final String newBuildPage)
            throws IOException, SAXException {
        var jenkins = getJenkins();
        jenkins.jenkins.setSecurityRealm(jenkins.createDummySecurityRealm());
        jenkins.jenkins.setAuthorizationStrategy(new MockAuthorizationStrategy()
                .grant(Jenkins.ADMINISTER)
                .everywhere()
                .to("alice"));
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", newJobPage, "new-build-page.flag", newBuildPage)));

        try (WebClient webClient =
                jenkins.createWebClient().withJavaScriptEnabled(false).withBasicCredentials("alice")) {
            return webClient.getPage(project);
        }
    }
}
