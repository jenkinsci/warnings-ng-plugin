package io.jenkins.plugins.analysis.warnings.steps;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.RunTab;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import java.io.IOException;
import java.util.List;
import org.htmlunit.html.DomNode;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

/**
 * Verifies that the trend of the warnings is shown in a card next to the Warnings card on the new build page. If the new build page is on, the new job
 * page has no trend. Other job pages keep their trend chart.
 */
class TrendOnNewPagesITest extends IntegrationTestWithJenkinsPerSuite {
    private static final String NEW_JOB_PAGE_FLAG = "new-job-page.flag.defaultValue";
    private static final String NEW_BUILD_PAGE_FLAG = "new-build-page.flag.defaultValue";
    private static final String ECLIPSE_LOG = "eclipse.txt";

    @AfterEach
    void clearFlags() {
        System.clearProperty(NEW_JOB_PAGE_FLAG);
        System.clearProperty(NEW_BUILD_PAGE_FLAG);
    }

    @Test
    void shouldNotShowTrendOnNewJobPageWithNewBuildPage() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();
        System.setProperty(NEW_JOB_PAGE_FLAG, "true");
        System.setProperty(NEW_BUILD_PAGE_FLAG, "true");

        var page = getPage(project.getUrl());

        assertThat(page.querySelectorAll(".echarts-trend")).isEmpty();
        assertThat(page.querySelectorAll(".test-trend-caption")).isEmpty();
    }

    @Test
    void shouldShowTrendOnNewJobPageWithClassicBuildPage() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();
        System.setProperty(NEW_JOB_PAGE_FLAG, "true");

        var page = getPage(project.getUrl());

        assertThat(page.querySelectorAll(".echarts-trend")).isNotEmpty();
    }

    @Test
    void shouldShowTrendOnClassicJobPage() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();

        var page = getPage(project.getUrl());

        assertThat(page.querySelectorAll(".echarts-trend")).isNotEmpty();
    }

    @Test
    void shouldShowTrendInCardOfBuildPage() throws IOException, SAXException {
        var project = createProjectWithTwoBuilds();
        Run<?, ?> first = project.getBuildByNumber(1);
        Run<?, ?> second = project.getBuildByNumber(2);
        System.setProperty(NEW_BUILD_PAGE_FLAG, "true");

        var page = getPage(second.getUrl());
        assertThat(findCards(page, "Warnings")).hasSize(1);
        var card = findCards(page, "Warnings Trend");
        assertThat(card).hasSize(1);
        DomNode chart = card.get(0).querySelector(".echarts-card-trend");
        assertThat(chart).isNotNull();
        assertThat(chart.getAttributes().getNamedItem("data-url-name").getNodeValue())
                .isEqualTo("warnings");

        var firstPage = getPage(first.getUrl());
        assertThat(findCards(firstPage, "Warnings")).hasSize(1);
        assertThat(findCards(firstPage, "Warnings Trend")).isEmpty();

        assertThat(new RunTab(second).getTrend().getCardChart().getConfigurableBuildTrendModel("{}"))
                .contains("\"buildNumbers\":[1,2]");
        assertThat(new RunTab(first).getTrend().getCardChart().isTrendVisible()).isFalse();
    }

    private FreeStyleProject createProjectWithTwoBuilds() {
        var project = createFreeStyleProjectWithWorkspaceFilesWithSuffix(ECLIPSE_LOG);
        enableEclipseWarnings(project);
        buildWithResult(project, Result.SUCCESS);
        buildWithResult(project, Result.SUCCESS);
        return project;
    }

    private HtmlPage getPage(final String url) throws IOException, SAXException {
        try (var webClient = getJenkins().createWebClient().withJavaScriptEnabled(false)) {
            return webClient.goTo(url);
        }
    }

    private List<DomNode> findCards(final HtmlPage page, final String title) {
        return page.querySelectorAll(".jenkins-card").stream()
                .filter(card -> card.querySelector(".jenkins-card__title")
                        .getTextContent()
                        .strip()
                        .equals(title))
                .toList();
    }
}
