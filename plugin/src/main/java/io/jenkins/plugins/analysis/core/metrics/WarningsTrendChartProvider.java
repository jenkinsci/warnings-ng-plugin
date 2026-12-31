package io.jenkins.plugins.analysis.core.metrics;

import hudson.model.Run;
import io.jenkins.plugins.analysis.core.charts.NewVersusFixedTrendChart;
import io.jenkins.plugins.analysis.core.charts.SeverityTrendChart;
import io.jenkins.plugins.analysis.core.model.AnalysisHistory;
import io.jenkins.plugins.analysis.core.model.ByIdResultSelector;
import io.jenkins.plugins.analysis.core.model.CompositeBuildResultsIterable;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import io.jenkins.plugins.analysis.core.model.RunTab;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jenkinsci.plugins.variant.OptionalExtension;

/**
 * Provides the trend charts of the warnings plugin. If a build has the results of several static analysis tools, there
 * is a chart with the warnings of all tools by severity. For each tool, there is a small chart with its warnings by
 * severity and a chart with the new and fixed warnings. Only one small chart is shown by default: the chart of all
 * tools, or the chart of the tool if there is only one tool. The other charts can be added by the user. All charts link
 * to the warnings tab of the build. A chart is available as soon as at least two builds have results.
 *
 * @author Ullrich Hafner
 */
@OptionalExtension(requirePlugins = "metrics-aggregation", ordinal = -30)
public class WarningsTrendChartProvider extends TrendChartProvider {
    static final String ALL_TOOLS_ID = "all";
    static final String NEW_VERSUS_FIXED_SUFFIX = ".new-fixed";

    @Override
    public String getId() {
        return WarningsMetricsProvider.ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.Warnings_displayName();
    }

    @Override
    public List<TrendChartDefinition> createCharts(final Run<?, ?> run) {
        var actions = run.getActions(ResultAction.class);

        List<TrendChartDefinition> charts = new ArrayList<>();
        if (actions.size() > 1) {
            var history = new CompositeBuildResultsIterable(run);
            var allTools = new TrendChartDefinition(
                    ALL_TOOLS_ID,
                    Messages.Warnings_allTools(),
                    configuration -> new SeverityTrendChart().create(history, configuration));
            if (history.hasMultipleResults()) {
                charts.add(getRunTabUrl(run).map(allTools::withUrl).orElse(allTools));
            }
        }
        for (ResultAction action : actions) {
            var history = createHistory(run, action);
            if (!history.hasMultipleResults()) {
                continue;
            }
            var name = getToolName(action);
            var url = getRunTabUrl(run).orElseGet(() -> getActionUrl(action));
            var severities = new TrendChartDefinition(
                            action.getId(),
                            name,
                            configuration -> new SeverityTrendChart().create(history, configuration))
                    .withUrl(url);
            if (actions.size() == 1) {
                charts.add(severities);
            } else {
                charts.add(severities.hiddenByDefault());
            }
            charts.add(new TrendChartDefinition(
                            action.getId() + NEW_VERSUS_FIXED_SUFFIX,
                            Messages.Warnings_newVersusFixed(name),
                            configuration -> new NewVersusFixedTrendChart().create(history, configuration))
                    .withUrl(url)
                    .hiddenByDefault());
        }
        return charts;
    }

    // fallback if there is no warnings tab: the details of the tool (the old UI)
    private String getActionUrl(final ResultAction action) {
        return Optional.ofNullable(action.getUrlName()).orElse(action.getId());
    }

    // the warnings tab shows the results of all tools, it is a transient action of the run
    private Optional<String> getRunTabUrl(final Run<?, ?> run) {
        return Optional.ofNullable(run.getAction(RunTab.class)).map(RunTab::getUrlName);
    }

    // the name of the action is empty if the user did not set a custom name, the label provider knows the default name
    private String getToolName(final ResultAction action) {
        return Optional.ofNullable(action.getLabelProvider().getName())
                .filter(StringUtils::isNotBlank)
                .orElse(action.getId());
    }

    private AnalysisHistory createHistory(final Run<?, ?> run, final ResultAction action) {
        return new AnalysisHistory(run, new ByIdResultSelector(action.getId()));
    }
}
