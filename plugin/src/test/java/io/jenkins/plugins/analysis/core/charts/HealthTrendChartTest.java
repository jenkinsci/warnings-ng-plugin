package io.jenkins.plugins.analysis.core.charts;

import static io.jenkins.plugins.analysis.core.charts.BuildResultStubs.*;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.*;
import static org.assertj.core.api.Assertions.*;

import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.line.LinesChartModel;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import io.jenkins.plugins.analysis.core.util.HealthDescriptor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests the class {@link HealthTrendChart}.
 *
 * @author Matthias Herpers
 */
class HealthTrendChartTest {
    @Test
    void shouldCreateHealthChart() {
        var healthDescriptor = new HealthDescriptor(5, 10, Severity.WARNING_NORMAL);
        var chart = new HealthTrendChart(healthDescriptor);

        List<BuildResult<AnalysisBuildResult>> resultsCheckStyle = createBuildResults();
        var model = chart.create(resultsCheckStyle, new ChartModelConfiguration());

        assertThatJson(model).node("domainAxisLabels").isArray().containsExactly("#1", "#2", "#3", "#4");
        assertThatJson(model).node("series").isArray().hasSize(3);
        assertThat(healthDescriptor.isEnabled()).isTrue();
        assertThat(model.getSeries().get(0).getName()).isEqualTo("Excellent");
        verifySeries(model, 0, 0, 5, 5, 5);
        assertThat(model.getSeries().get(1).getName()).isEqualTo("Satisfactory");
        verifySeries(model, 1, 0, 0, 5, 5);
        assertThat(model.getSeries().get(2).getName()).isEqualTo("Failing");
        verifySeries(model, 2, 0, 0, 0, 5);
    }

    @Test
    void shouldShowAllIssuesAsFailingWhenHealthyIsZero() {
        var healthDescriptor = new HealthDescriptor(0, 10, Severity.WARNING_NORMAL);
        var chart = new HealthTrendChart(healthDescriptor);

        var model = chart.create(createBuildResults(), new ChartModelConfiguration());

        verifySeries(model, 0, 0, 0, 0, 0);
        verifySeries(model, 1, 0, 0, 0, 0);
        verifySeries(model, 2, 0, 5, 10, 15);
    }

    @Test
    void shouldRespectMinimumSeverityWhenHealthyIsZero() {
        var healthDescriptor = new HealthDescriptor(0, 10, Severity.WARNING_HIGH);
        var chart = new HealthTrendChart(healthDescriptor);

        var results = List.of(
                createResult(1, 0, 0, 0, 5),
                createResult(2, 0, 0, 5, 5),
                createResult(3, 0, 5, 0, 5),
                createResult(4, 1, 0, 0, 5));
        var model = chart.create(results, new ChartModelConfiguration());

        verifySeries(model, 0, 5, 10, 0, 0);
        verifySeries(model, 1, 0, 0, 0, 0);
        verifySeries(model, 2, 0, 0, 10, 6);
    }

    @Test
    void shouldCreateFallbackChartIfHealthIsDisabled() {
        var healthDescriptor = new HealthDescriptor(-1, -1, Severity.WARNING_NORMAL);
        var chart = new HealthTrendChart(healthDescriptor);

        List<BuildResult<AnalysisBuildResult>> resultsCheckStyle = createBuildResults();
        var model = chart.create(resultsCheckStyle, new ChartModelConfiguration());

        assertThatJson(model).node("domainAxisLabels").isArray().containsExactly("#1", "#2", "#3", "#4");
        assertThatJson(model).node("series").isArray().hasSize(1);
        assertThat(healthDescriptor.isEnabled()).isFalse();
        assertThat(model.getSeries().get(0).getName()).isEqualTo("Total (health report disabled)");
        verifySeries(model, 0, 0, 5, 10, 15);
    }

    @ParameterizedTest
    @CsvSource({"5, 0", "5, 5", "5, 3"})
    void shouldCreateFallbackChartIfThresholdsAreInvalid(final int healthy, final int unhealthy) {
        var healthDescriptor = new HealthDescriptor(healthy, unhealthy, Severity.WARNING_NORMAL);
        var chart = new HealthTrendChart(healthDescriptor);

        var model = chart.create(createBuildResults(), new ChartModelConfiguration());

        assertThat(model.getSeries()).hasSize(1);
        assertThat(model.getSeries().get(0).getName()).isEqualTo("Total (health report disabled)");
        verifySeries(model, 0, 0, 5, 10, 15);
    }

    private List<BuildResult<AnalysisBuildResult>> createBuildResults() {
        List<BuildResult<AnalysisBuildResult>> resultsCheckStyle = new ArrayList<>();
        resultsCheckStyle.add(createResult(1, 0, 0, 0, 0));
        resultsCheckStyle.add(createResult(2, 0, 5, 0, 0));
        resultsCheckStyle.add(createResult(3, 0, 5, 5, 0));
        resultsCheckStyle.add(createResult(4, 0, 5, 5, 5));
        return resultsCheckStyle;
    }

    private void verifySeries(final LinesChartModel model, final int index, final double... numbers) {
        for (int i = 0; i < numbers.length; i++) {
            assertThat(model.getSeries().get(index).getData().get(i)).isEqualTo(numbers[i]);
        }
    }
}
