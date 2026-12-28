package io.jenkins.plugins.analysis.core.model;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import edu.hm.hafner.analysis.ParsingCanceledException;
import hudson.FilePath;
import hudson.model.Run;
import hudson.model.TaskListener;
import io.jenkins.plugins.util.LogHandler;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ReportScanningToolTest {
    @Test
    void shouldCancelScanningWhenEnvironmentResolutionIsInterrupted() throws Exception {
        var tool = spy(new ReportScanningToolStubForTesting(null));
        tool.setPattern("**/report.xml");
        doReturn("**/report.xml").when(tool).getActualPattern();
        Run<?, ?> run = mock(Run.class);
        when(run.getEnvironment(TaskListener.NULL)).thenThrow(new InterruptedException());
        var workspace = mock(FilePath.class);
        var logger = mock(LogHandler.class);

        assertThrows(ParsingCanceledException.class, () -> tool.scan(run, workspace, StandardCharsets.UTF_8, logger));
        verifyNoInteractions(workspace, logger);
    }
}
