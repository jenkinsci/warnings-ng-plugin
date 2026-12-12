package io.jenkins.plugins.analysis.core.charts;

import edu.hm.hafner.echarts.line.SeriesBuilder;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import java.util.Map;
import java.util.Map.Entry;
import java.util.stream.Collectors;

/**
 * Builds the series for a line chart showing the total of issues for each tool.
 *
 * @author Ullrich Hafner
 */
public class ToolSeriesBuilder extends SeriesBuilder<AnalysisBuildResult> {
    @Override
    protected Map<String, Double> computeSeries(final AnalysisBuildResult current) {
        return current.getSizePerOrigin().entrySet().stream()
                .collect(Collectors.toMap(
                        Entry::getKey, entry -> entry.getValue().doubleValue()));
    }
}
