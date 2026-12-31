package io.jenkins.plugins.analysis.core.charts;

import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.echarts.line.SeriesBuilder;
import io.jenkins.plugins.analysis.core.util.AnalysisBuildResult;
import io.jenkins.plugins.analysis.core.util.HealthDescriptor;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds the series for a graph showing all warnings by health descriptor.
 *
 * @author Ullrich Hafner
 */
public class HealthSeriesBuilder extends SeriesBuilder<AnalysisBuildResult> {
    static final String HEALTHY = "healthy";
    static final String BETWEEN = "between";
    static final String UNHEALTHY = "unhealthy";
    static final String TOTAL = "total";

    private final HealthDescriptor healthDescriptor;

    /**
     * Creates a new instance of {@link HealthSeriesBuilder}.
     *
     * @param healthDescriptor
     *         the health descriptor to determine the colors of the graph
     */
    public HealthSeriesBuilder(final HealthDescriptor healthDescriptor) {
        super();

        this.healthDescriptor = healthDescriptor;
    }

    @Override
    protected Map<String, Double> computeSeries(final AnalysisBuildResult current) {
        Map<String, Double> series = new HashMap<>();
        int remainder = current.getTotalSize();

        if (healthDescriptor.isEnabled()) {
            int healthy = healthDescriptor.getHealthy();
            if (healthy == 0) {
                boolean isHealthy = countRelevantIssues(current) == 0;
                series.put(HEALTHY, isHealthy ? remainder : 0.0);
                series.put(BETWEEN, 0.0);
                series.put(UNHEALTHY, isHealthy ? 0.0 : remainder);
                return series;
            }
            series.put(HEALTHY, (double) Math.min(remainder, healthy));

            int range = healthDescriptor.getUnhealthy() - healthy;
            remainder -= healthy;
            if (remainder > 0) {
                series.put(BETWEEN, (double) Math.min(remainder, range));
                remainder -= range;
                series.put(UNHEALTHY, (double) Math.max(remainder, 0));
            } else {
                series.put(BETWEEN, 0.0);
                series.put(UNHEALTHY, 0.0);
            }
        } else { // at least a graph should be shown if the health reporting has been disabled in the meantime
            series.put(TOTAL, (double) current.getTotalSize());
        }

        return series;
    }

    /**
     * Uses the same severity threshold as {@code HealthReportBuilder}.
     *
     * @param current
     *         the current build result
     * @return the number of issues at or above the minimum severity
     */
    private int countRelevantIssues(final AnalysisBuildResult current) {
        int count = 0;
        for (Severity severity : Severity.collectSeveritiesFrom(healthDescriptor.getMinimumSeverity())) {
            count += current.getTotalSizeOf(severity);
        }
        return count;
    }
}
