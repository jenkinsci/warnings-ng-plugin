package io.jenkins.plugins.analysis.warnings.tasks;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.assertThat;

import hudson.model.FreeStyleProject;
import io.jenkins.plugins.analysis.core.steps.IssuesRecorder;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.List;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.htmlunit.html.HtmlInput;
import org.htmlunit.html.HtmlTextArea;
import org.htmlunit.util.NameValuePair;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule.WebClient;
import org.xml.sax.SAXException;

class OpenTasksValidationITest extends IntegrationTestWithJenkinsPerSuite {
    @Test
    void shouldValidateExampleUsingConfigurationForm() throws IOException, URISyntaxException, SAXException {
        var jenkins = getJenkins();
        var job = jenkins.createFreeStyleProject();
        var recorder = new IssuesRecorder();
        recorder.setTools(new OpenTasks());
        job.getPublishersList().add(recorder);

        try (var client = jenkins.createWebClient()) {
            var page = client.getPage(job, "configure");
            HtmlInput highTags = page.getFirstByXPath("//input[@name='_.highTags']");
            HtmlTextArea example = page.getFirstByXPath("//textarea[@name='_.example']");
            assertThat(highTags).isNotNull();
            assertThat(example).isNotNull();
            highTags.setValueAttribute("TODO");
            example.setText("// todo: fix");
            var response = validateExample(
                    client,
                    job,
                    List.of(
                            new NameValuePair(example.getNameAttribute().substring(2), example.getText()),
                            new NameValuePair(highTags.getNameAttribute().substring(2), highTags.getValueAttribute()),
                            new NameValuePair("ignoreCase", "true")));
            assertThat(response).contains("One open task: TODO - fix");
        }
    }

    @Test
    void shouldValidateRegularExpressionModeFromTheForm() throws IOException, URISyntaxException {
        var jenkins = getJenkins();
        var job = jenkins.createFreeStyleProject();
        try (var client = jenkins.createWebClient()) {
            var response = validateExample(
                    client,
                    job,
                    List.of(
                            new NameValuePair("example", "// TODO: fix"),
                            new NameValuePair("highTags", "("),
                            new NameValuePair("isRegularExpression", "true")));
            assertThat(response).contains("invalid regular expression");
        }
    }

    private String validateExample(
            final WebClient client, final FreeStyleProject job, final List<NameValuePair> parameters)
            throws IOException, URISyntaxException {
        var url = getJenkins()
                .getURL()
                .toURI()
                .resolve(job.getUrl() + "descriptorByName/open-tasks/checkExample")
                .toURL();
        var request = new WebRequest(url, HttpMethod.POST);
        request.setRequestParameters(parameters);
        return client.getPage(client.addCrumb(request)).getWebResponse().getContentAsString();
    }
}
