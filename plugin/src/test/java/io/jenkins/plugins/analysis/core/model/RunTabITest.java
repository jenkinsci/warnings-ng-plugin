package io.jenkins.plugins.analysis.core.model;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import hudson.model.Run;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import java.io.IOException;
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
    @Issue("jenkinsci/jenkins#27745")
    void shouldRedirectToIssuesPageIfRunHasNoSuchIssue(final String page) throws IOException, SAXException {
        Run<?, ?> run = buildSuccessfully(createFreeStyleProject());

        try (var webClient = getJenkins().createWebClient()) {
            var response = webClient.goTo(run.getUrl() + page).getWebResponse();

            assertThat(response.getStatusCode()).isEqualTo(200);
            assertThat(response.getWebRequest().getUrl().toString())
                    .endsWith(run.getUrl() + RunTab.URL + "/" + IssuesPageModel.URL + "/");
        }
    }
}
