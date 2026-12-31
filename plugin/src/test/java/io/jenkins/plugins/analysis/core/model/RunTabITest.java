package io.jenkins.plugins.analysis.core.model;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import hudson.model.Result;
import hudson.model.Run;
import hudson.model.User;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import io.jenkins.plugins.analysis.warnings.Eclipse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.DomElement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junitpioneer.jupiter.Issue;
import org.xml.sax.SAXException;

/**
 * Integration tests for the {@link RunTab} that resolve the URLs of the tab in a running Jenkins instance.
 */
class RunTabITest extends IntegrationTestWithJenkinsPerSuite {
    /**
     * Verifies that the links to the affected files of issues that do not exist in the run redirect to the issues
     * page of the run. Such URLs are created by the previous and next build links of a source code page.
     *
     * @param page
     *         the source code page of the Warnings tab, relative to the URL of the run
     *
     * @throws IOException
     *         if the page could not be requested
     * @throws SAXException
     *         if the page could not be parsed
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(
            strings = {
                "warnings/source.00000000-0000-0000-0000-000000000000",
                "warnings/source.00000000-0000-0000-0000-000000000000/"
            })
    @Issue("https://github.com/jenkinsci/jenkins/issues/27745")
    void shouldRedirectToIssuesPageIfRunHasNoSuchIssue(final String page) throws IOException, SAXException {
        Run<?, ?> run = buildSuccessfully(createFreeStyleProject());

        try (var webClient = getJenkins().createWebClient()) {
            var response = webClient.goTo(run.getUrl() + page).getWebResponse();

            assertThat(response.getStatusCode()).isEqualTo(200);
            assertThat(response.getWebRequest().getUrl().toString())
                    .endsWith(run.getUrl() + RunTab.URL + "/" + IssuesPageModel.URL + "/");
        }
    }

    /**
     * Verifies that the side panel links to the trend as soon as two builds have results.
     *
     * @throws IOException
     *         if the page could not be requested
     * @throws SAXException
     *         if the page could not be parsed
     */
    @Test
    void shouldShowTrendLinkIfTwoBuildsHaveResults() throws IOException, SAXException {
        var project = createFreeStyleProject();
        createFileInWorkspace(project, "eclipse-issues.txt", "");
        enableWarnings(project, configurePattern(new Eclipse()));
        Run<?, ?> first = buildWithResult(project, Result.SUCCESS);
        Run<?, ?> second = buildWithResult(project, Result.SUCCESS);

        assertThat(getLinks(first))
                .anyMatch(link -> link.endsWith("/treemap"))
                .noneMatch(link -> link.endsWith("/trend"));
        assertThat(getLinks(second))
                .anyMatch(link -> link.endsWith("/treemap"))
                .anyMatch(link -> link.endsWith("/trend"));
    }

    private List<String> getLinks(final Run<?, ?> run) throws IOException, SAXException {
        var jenkins = getJenkins();
        jenkins.jenkins.setSecurityRealm(jenkins.createDummySecurityRealm());
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-build-page.flag", "true")));

        try (var webClient =
                jenkins.createWebClient().withJavaScriptEnabled(false).withBasicCredentials("alice")) {
            return webClient.goTo(run.getUrl() + "warnings/overview").querySelectorAll("#side-panel a").stream()
                    .map(DomElement.class::cast)
                    .map(link -> link.getAttribute("href"))
                    .toList();
        }
    }
}
