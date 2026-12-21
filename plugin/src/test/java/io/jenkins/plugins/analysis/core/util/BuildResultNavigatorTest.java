package io.jenkins.plugins.analysis.core.util;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import hudson.PermalinkList;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.PermalinkProjectAction.Permalink;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link BuildResultNavigator}.
 *
 * @author Ullrich Hafner
 */
class BuildResultNavigatorTest {
    @Test
    void shouldNavigateToTheSelectedBuild() {
        var navigator = new BuildResultNavigator();

        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(),
                        "http://localhost:8080/job/pipeline-analysis-model/30/spotbugs/something",
                        "spotbugs",
                        "111"))
                .contains("http://localhost:8080/job/pipeline-analysis-model/111/spotbugs");
        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(),
                        "http://localhost:8080/job/pipeline-analysis-model/30/spotbugs/something/else",
                        "spotbugs",
                        "111"))
                .contains("http://localhost:8080/job/pipeline-analysis-model/111/spotbugs");
        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(),
                        "http://localhost:8080/job/pipeline-analysis-model/30/spotbugs",
                        "spotbugs",
                        "111"))
                .contains("http://localhost:8080/job/pipeline-analysis-model/111/spotbugs");
    }

    @Test
    void shouldPreserveContextPathThatLooksLikeABuildResult() {
        var navigator = new BuildResultNavigator();
        var job = "https://ci.example.org/lastBuild/spotbugs/job/team/job/project/";

        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild("job/team/job/project/"), job + "30/spotbugs", "spotbugs", "111"))
                .contains(job + "111/spotbugs");
    }

    @Test
    void shouldNavigateFromBuildPermalinks() {
        var navigator = new BuildResultNavigator();
        var job = "https://ci.example.org/jenkins/job/team/job/project/";

        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild("job/team/job/project/"),
                        job + "lastSuccessfulBuild/spotbugs/details?tab=all",
                        "spotbugs",
                        "111"))
                .contains(job + "111/spotbugs");
        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild("job/team/job/project/"), job + "lastBuild/spotbugs/", "spotbugs", "111"))
                .contains(job + "111/spotbugs");
    }

    @Test
    void shouldPreserveFolderViewWhenSwitchingBuilds() {
        var navigator = new BuildResultNavigator();
        var build = createBuild("job/team/job/project/");
        var job = "https://ci.example.org/job/team/view/QA/job/project/";

        assertThat(navigator.getSameUrlForOtherBuild(build, job + "30/spotbugs", "spotbugs", "111"))
                .contains(job + "111/spotbugs");
        assertThat(navigator.getSameUrlForOtherBuild(build, job + "lastBuild/spotbugs", "spotbugs", "111"))
                .contains(job + "111/spotbugs");
        assertThat(navigator.getSameUrlForOtherBuild(
                        build, job.replace("team", "other") + "30/spotbugs", "spotbugs", "111"))
                .isEmpty();
    }

    @Test
    void shouldIgnoreUnrelatedPaths() {
        var navigator = new BuildResultNavigator();
        var job = "https://ci.example.org/job/pipeline-analysis-model/";

        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(), "https://ci.example.org/job/other/30/spotbugs", "spotbugs", "111"))
                .isEmpty();

        assertThat(navigator.getSameUrlForOtherBuild(createBuild(), job + "30/spotbugs-extra", "spotbugs", "111"))
                .isEmpty();
        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(), job + "31/spotbugs?from=/30/spotbugs", "spotbugs", "111"))
                .isEmpty();
    }

    @Test
    void shouldSkipMissingBuild() {
        var navigator = new BuildResultNavigator();

        FreeStyleProject job = mock(FreeStyleProject.class);
        FreeStyleBuild currentBuild = mock(FreeStyleBuild.class);
        when(currentBuild.getNumber()).thenReturn(30);
        when(currentBuild.getParent()).thenReturn(job);

        assertThat(navigator.getSameUrlForOtherBuild(
                        currentBuild,
                        "http://localhost:8080/job/pipeline-analysis-model/30/spotbugs/something",
                        "spotbugs",
                        "111"))
                .isEmpty();
    }

    @Test
    void shouldSkipBrokenNextBuildNumber() {
        var navigator = new BuildResultNavigator();

        assertThat(navigator.getSameUrlForOtherBuild(
                        mock(FreeStyleBuild.class),
                        "http://localhost:8080/job/pipeline-analysis-model/30/spotbugs/something",
                        "spotbugs",
                        "##"))
                .isEmpty();
    }

    @Test
    void shouldSkipOtherUrl() {
        var navigator = new BuildResultNavigator();

        assertThat(navigator.getSameUrlForOtherBuild(
                        createBuild(), "http://localhost:8080/job/pipeline-analysis-model/", "spotbugs", "111"))
                .isEmpty();
    }

    private FreeStyleBuild createBuild() {
        return createBuild("job/pipeline-analysis-model/");
    }

    private FreeStyleBuild createBuild(final String jobUrl) {
        FreeStyleProject job = mock(FreeStyleProject.class);
        when(job.getUrl()).thenReturn(jobUrl);
        when(job.getBuildByNumber(111)).thenReturn(mock(FreeStyleBuild.class));
        var links = new PermalinkList();
        for (String id : new String[] {"lastBuild", "lastSuccessfulBuild"}) {
            var link = mock(Permalink.class);
            when(link.getId()).thenReturn(id);
            links.add(link);
        }
        when(job.getPermalinks()).thenReturn(links);

        FreeStyleBuild currentBuild = mock(FreeStyleBuild.class);
        when(currentBuild.getNumber()).thenReturn(30);
        when(currentBuild.getParent()).thenReturn(job);
        return currentBuild;
    }
}
