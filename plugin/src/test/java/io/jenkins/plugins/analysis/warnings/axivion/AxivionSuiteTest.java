package io.jenkins.plugins.analysis.warnings.axivion;

import static io.jenkins.plugins.analysis.core.assertions.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import edu.hm.hafner.analysis.ParsingCanceledException;
import hudson.model.Run;
import hudson.model.TaskListener;
import org.junit.jupiter.api.Test;

class AxivionSuiteTest {
    private static AxivionSuite newTool(final String projectUrl) {
        return new AxivionSuite(projectUrl, "", "");
    }

    @Test
    void shouldCancelWhenEnvironmentResolutionIsInterrupted() throws Exception {
        Run<?, ?> run = mock(Run.class);
        when(run.getEnvironment(TaskListener.NULL)).thenThrow(new InterruptedException("Scan interrupted"));

        assertThatThrownBy(() -> AxivionSuite.expandBaseDir(run, "$WORKSPACE"))
                .isInstanceOf(ParsingCanceledException.class);
        assertThatThrownBy(() -> AxivionSuite.expandProjectUrl(run, "https://example.org/$PROJECT"))
                .isInstanceOf(ParsingCanceledException.class);
    }

    @Test
    void projectUrlWithEnvironmentVariablesArePreserved() {
        // Test with ${VAR} syntax
        assertThat(newTool("http://localhost:9090/axivion/projects/${BUILD_VARIANT}")
                        .getProjectUrl())
                .isEqualTo("http://localhost:9090/axivion/projects/${BUILD_VARIANT}");

        // Test with $VAR syntax
        assertThat(newTool("http://localhost:9090/axivion/projects/$BUILD_VARIANT")
                        .getProjectUrl())
                .isEqualTo("http://localhost:9090/axivion/projects/$BUILD_VARIANT");

        // Test with multiple environment variables
        assertThat(newTool("http://${HOST}:${PORT}/axivion/projects/${PROJECT}").getProjectUrl())
                .isEqualTo("http://${HOST}:${PORT}/axivion/projects/${PROJECT}");

        // Test with environment variable in path
        assertThat(newTool("https://axivion.com/projects/${PROJECT_NAME}/dashboard")
                        .getProjectUrl())
                .isEqualTo("https://axivion.com/projects/${PROJECT_NAME}/dashboard");
    }

    @Test
    void projectUrlWithMixedEnvironmentVariablesAndSpaces() {
        // URL with both environment variable and spaces should preserve the environment variable
        assertThat(newTool("http://localhost:9090/axivion/projects/${BUILD_VARIANT} name")
                        .getProjectUrl())
                .isEqualTo("http://localhost:9090/axivion/projects/${BUILD_VARIANT} name");
    }
}
