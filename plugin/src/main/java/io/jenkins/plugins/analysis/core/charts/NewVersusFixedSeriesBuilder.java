package io.jenkins.plugins.analysis.core.charts;

import edu.hm.hafner.echarts.line.SeriesBuilder;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds the model for a trend chart showing the relationship between new and fixed issues for a given number of
 * builds.
 *
 * @author Ullrich Hafner
 */
public class NewVersusFixedSeriesBuilder extends SeriesBuilder<AnalysisBuildResult> {
    static final String NEW = "new";
    static final String FIXED = "fixed";

    @Override
    protected Map<String, Double> computeSeries(final AnalysisBuildResult current) {
        Map<String, Double> series = new HashMap<>();
        series.put(NEW, (double) current.getNewSize());
        series.put(FIXED, (double) current.getFixedSize());
        return series;
    }
}
