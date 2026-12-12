package io.jenkins.plugins.analysis.core.charts;

import static edu.hm.hafner.analysis.Severity.*;
import static io.jenkins.plugins.analysis.core.charts.BuildResultStubs.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.ChartModelConfiguration.AxisType;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link SeveritySeriesBuilder}.
 *
 * @author Ullrich Hafner
 */
class SeveritySeriesBuilderTest {
    /** Verifies that an empty list of builds produces no data. */
    @Test
    void shouldHaveEmptyDataSetForEmptyIterator() {
        var builder = new SeveritySeriesBuilder();

        var model = builder.createDataSet(createConfiguration(), new ArrayList<>());

        assertThat(model.getDomainAxisSize()).isEqualTo(0);
        assertThat(model.getDataSetIds()).isEmpty();
    }

    private ChartModelConfiguration createConfiguration() {
        ChartModelConfiguration configuration = mock(ChartModelConfiguration.class);
        when(configuration.getAxisType()).thenReturn(AxisType.BUILD);
        return configuration;
    }

    /**
     * Verifies that a list with one build result produces one column with rows containing the correct number of issues
     * per priority.
     */
    @Test
    void shouldHaveThreeValuesForSingleBuild() {
        var builder = new SeveritySeriesBuilder();

        BuildResult<AnalysisBuildResult> singleResult = createResult(1, 0, 1, 2, 3);

        var dataSet = builder.createDataSet(createConfiguration(), Set.of(singleResult));

        assertThat(dataSet.getDomainAxisSize()).isEqualTo(1);
        assertThat(dataSet.getDomainAxisLabels()).containsExactly("#1");

        assertThat(dataSet.getDataSetIds())
                .containsExactlyInAnyOrder(
                        ERROR.getName(), WARNING_HIGH.getName(), WARNING_NORMAL.getName(), WARNING_LOW.getName());

        assertThat(dataSet.getSeries(WARNING_HIGH.getName())).containsExactly(1.0);
        assertThat(dataSet.getSeries(WARNING_NORMAL.getName())).containsExactly(2.0);
        assertThat(dataSet.getSeries(WARNING_LOW.getName())).containsExactly(3.0);
        assertThat(dataSet.getSeries(ERROR.getName())).containsExactly(0.0);
    }

    /**
     * Verifies that the number of builds in the chart is limited by the {@link ChartModelConfiguration} settings.
     */
    @Test
    void shouldHaveNotMoreValuesThatAllowed() {
        var builder = new SeveritySeriesBuilder();

        var configuration = createConfiguration();
        when(configuration.getBuildCount()).thenReturn(3);
        when(configuration.isBuildCountDefined()).thenReturn(true);

        var dataSet = builder.createDataSet(
                configuration,
                Arrays.asList(
                        createResult(4, 4000, 400, 40, 4),
                        createResult(3, 3000, 300, 30, 3),
                        createResult(2, 2000, 200, 20, 2),
                        createResult(1, 1000, 100, 10, 1)));

        assertThat(dataSet.getDomainAxisSize()).isEqualTo(3);
        assertThat(dataSet.getDomainAxisLabels()).containsExactly("#2", "#3", "#4");

        assertThat(dataSet.getDataSetIds())
                .containsExactlyInAnyOrder(
                        ERROR.getName(), WARNING_HIGH.getName(), WARNING_NORMAL.getName(), WARNING_LOW.getName());

        assertThat(dataSet.getSeries(ERROR.getName())).containsExactly(2000.0, 3000.0, 4000.0);
        assertThat(dataSet.getSeries(WARNING_HIGH.getName())).containsExactly(200.0, 300.0, 400.0);
        assertThat(dataSet.getSeries(WARNING_NORMAL.getName())).containsExactly(20.0, 30.0, 40.0);
        assertThat(dataSet.getSeries(WARNING_LOW.getName())).containsExactly(2.0, 3.0, 4.0);
    }
}
