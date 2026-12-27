package io.jenkins.plugins.analysis.warnings.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import java.util.List;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.htmlunit.util.NameValuePair;
import org.junit.jupiter.api.Test;

class OpenTasksValidationITest extends IntegrationTestWithJenkinsPerSuite {
    @Test
    void shouldValidateExampleUsingFormFieldNames() throws Exception {
        var jenkins = getJenkins();
        var job = jenkins.createFreeStyleProject();
        try (var client = jenkins.createWebClient()) {
            var url = jenkins.getURL()
                    .toURI()
                    .resolve(job.getUrl() + "descriptorByName/open-tasks/checkExample")
                    .toURL();
            var request = new WebRequest(url, HttpMethod.POST);
            request.setRequestParameters(List.of(
                    new NameValuePair("example", "// todo: fix"),
                    new NameValuePair("highTags", "TODO"),
                    new NameValuePair("normalTags", ""),
                    new NameValuePair("lowTags", ""),
                    new NameValuePair("ignoreCase", "true"),
                    new NameValuePair("isRegularExpression", "false")));

            var response =
                    client.getPage(client.addCrumb(request)).getWebResponse().getContentAsString();
            assertThat(response).contains("One open task: TODO - fix");
        }
    }

    @Test
    void shouldValidateRegularExpressionModeFromTheForm() throws Exception {
        var jenkins = getJenkins();
        var job = jenkins.createFreeStyleProject();
        try (var client = jenkins.createWebClient()) {
            var url = jenkins.getURL()
                    .toURI()
                    .resolve(job.getUrl() + "descriptorByName/open-tasks/checkExample")
                    .toURL();
            var request = new WebRequest(url, HttpMethod.POST);
            request.setRequestParameters(List.of(
                    new NameValuePair("example", "// TODO: fix"),
                    new NameValuePair("highTags", "("),
                    new NameValuePair("isRegularExpression", "true")));

            var response =
                    client.getPage(client.addCrumb(request)).getWebResponse().getContentAsString();
            assertThat(response).contains("invalid regular expression");
        }
    }
}
