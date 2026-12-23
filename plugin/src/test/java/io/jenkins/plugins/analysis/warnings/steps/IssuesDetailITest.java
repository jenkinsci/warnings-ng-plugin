package io.jenkins.plugins.analysis.warnings.steps;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.*;

import hudson.model.Result;
import io.jenkins.plugins.analysis.core.model.IssuesDetail;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import io.jenkins.plugins.analysis.warnings.Cpd;
import org.junit.jupiter.api.Test;

/**
 * Integration tests of {@link IssuesDetail}.
 *
 * @author Ullrich Hafner
 */
class IssuesDetailITest extends IntegrationTestWithJenkinsPerSuite {
    private static final String CPD_REPORT = "dry/cpd.xml";
    private static final String PREFIX = "http://localhost:8080/jenkins/";

    @Test
    void shouldNavigateToSameResultsOfOtherBuild() {
        var project = createFreeStyleProjectWithWorkspaceFilesWithSuffix(CPD_REPORT);
        enableGenericWarnings(project, new Cpd());

        scheduleBuildAndAssertStatus(project, Result.SUCCESS);
        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        var detail = result.getOwner().getAction(ResultAction.class).getTarget();
        var jobUrl = PREFIX + project.getUrl();

        assertThat(detail.getUrlForBuild("#1", jobUrl + "2/cpd/")).isEqualTo(jobUrl + "1/cpd");
        assertThat(detail.getUrlForBuild("#1", jobUrl + "lastBuild/cpd/table/?page=2#tool=cpd&show=all"))
                .isEqualTo(jobUrl + "1/cpd");
        assertThat(detail.getUrlForBuild("#2", jobUrl + "2/cpd/")).isEqualTo(jobUrl + "2/cpd");

        assertThat(detail.getUrlForBuild("#3", jobUrl + "2/cpd/")).isEmpty();
        assertThat(detail.getUrlForBuild("#1", jobUrl + "2/pmd/")).isEmpty();
        assertThat(detail.getUrlForBuild("#1", PREFIX + "job/other/2/cpd/")).isEmpty();
    }
}
