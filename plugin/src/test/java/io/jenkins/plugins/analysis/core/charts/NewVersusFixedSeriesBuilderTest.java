package io.jenkins.plugins.analysis.core.charts;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import io.jenkins.plugins.analysis.core.util.StaticAnalysisRun;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link NewVersusFixedSeriesBuilder}.
 *
 * @author Veronika Zwickenpflug
 */
class NewVersusFixedSeriesBuilderTest {
    @Test
    void testComputeSeries() {
        int newSize = 3;
        int fixedSize = 5;

        StaticAnalysisRun run = mock(StaticAnalysisRun.class);
        when(run.getNewSize()).thenReturn(newSize);
        when(run.getFixedSize()).thenReturn(fixedSize);

        var builder = new NewVersusFixedSeriesBuilder();
        Map<String, Double> series = builder.computeSeries(run);

        assertThat(series).hasSize(2);
        assertThat(series).containsEntry(NewVersusFixedSeriesBuilder.NEW, (double) newSize);
        assertThat(series).containsEntry(NewVersusFixedSeriesBuilder.FIXED, (double) fixedSize);
    }
}
