package io.jenkins.plugins.analysis.core.charts;

import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.echarts.line.SeriesBuilder;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds the series for a stacked line chart showing all issues by severity.
 *
 * @author Ullrich Hafner
 */
public class SeveritySeriesBuilder extends SeriesBuilder<AnalysisBuildResult> {
    @Override
    protected Map<String, Double> computeSeries(final AnalysisBuildResult current) {
        Map<String, Double> series = new HashMap<>();
        for (Severity severity : Severity.getPredefinedValues()) {
            series.put(severity.getName(), (double) current.getTotalSizeOf(severity));
        }
        return series;
    }
}
