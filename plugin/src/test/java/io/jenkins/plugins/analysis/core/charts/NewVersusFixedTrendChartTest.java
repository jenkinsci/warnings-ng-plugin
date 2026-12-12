package io.jenkins.plugins.analysis.core.charts;

import static io.jenkins.plugins.analysis.core.charts.BuildResultStubs.*;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.*;

import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.line.LineSeries;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import io.jenkins.plugins.echarts.JenkinsPalette;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link NewVersusFixedTrendChart}.
 *
 * @author Fabian Janker
 */
class NewVersusFixedTrendChartTest {
    @Test
    void shouldCreateLinesChartModel() {
        var chart = new NewVersusFixedTrendChart();

        List<BuildResult<AnalysisBuildResult>> results = new ArrayList<>();
        results.add(createResultWithNewAndFixedIssues(2, 20, 21));
        results.add(createResultWithNewAndFixedIssues(1, 10, 11));

        var model = chart.create(results, new ChartModelConfiguration());

        verifySeries(model.getSeries().get(0), JenkinsPalette.RED, "New", 10, 20);
        verifySeries(model.getSeries().get(1), JenkinsPalette.GREEN, "Fixed", 11, 21);

        assertThatJson(model)
                .node("domainAxisLabels")
                .isArray()
                .hasSize(2)
                .contains("#1")
                .contains("#2");

        assertThatJson(model).node("series").isArray().hasSize(2);
    }

    private void verifySeries(
            final LineSeries series,
            final JenkinsPalette normalColor,
            final String newVersusFixedSeriesBuilderName,
            final double... values) {
        assertThatJson(series).node("itemStyle").node("color").isEqualTo(normalColor.normal());
        assertThatJson(series).node("name").isEqualTo(newVersusFixedSeriesBuilderName);
        for (double value : values) {
            assertThatJson(series).node("data").isArray().hasSize(values.length).contains(value);
        }
    }
}
