package io.jenkins.plugins.analysis.core.metrics;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import io.jenkins.plugins.analysis.core.model.RunTab;
import io.jenkins.plugins.analysis.core.model.StaticAnalysisLabelProvider;
import io.jenkins.plugins.metrics.model.TileSize;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests the class {@link WarningsTrendChartProvider}.
 *
 * @author Ullrich Hafner
 */
class WarningsTrendChartProviderTest {
    @Test
    void shouldUseIdAndNameOfWarnings() {
        var provider = new WarningsTrendChartProvider();

        assertThat(provider.getId()).isEqualTo("warnings");
        assertThat(provider.getDisplayName()).isEqualTo(Messages.Warnings_displayName());
    }

    @Test
    void shouldHaveNoChartsWithoutResults() {
        assertThat(new WarningsTrendChartProvider().createCharts(createRun())).isEmpty();
    }

    @Test
    void shouldCreateChartsOfSingleTool() {
        var charts = new WarningsTrendChartProvider().createCharts(createRun(createAction("spotbugs", "SpotBugs")));

        assertThat(charts).extracting(TrendChartDefinition::getId).containsExactly("spotbugs", "spotbugs.new-fixed");
        assertThat(charts.get(0).getDisplayName()).isEqualTo("SpotBugs");
        assertThat(charts.get(0).getDefaultSize()).isEqualTo(TileSize.SMALL);
        assertThat(charts.get(0).isVisibleByDefault()).isTrue();
        assertThat(charts.get(0).getUrl()).contains("warnings");
        assertThat(charts.get(1).getDisplayName()).isEqualTo(Messages.Warnings_newVersusFixed("SpotBugs"));
        assertThat(charts.get(1).isVisibleByDefault()).isFalse();
        assertThat(charts.get(1).getUrl()).contains("warnings");
    }

    @Test
    void shouldAddChartOfAllToolsForSeveralTools() {
        var charts = new WarningsTrendChartProvider()
                .createCharts(createRun(createAction("spotbugs", "SpotBugs"), createAction("pmd", "PMD")));

        assertThat(charts)
                .extracting(TrendChartDefinition::getId)
                .containsExactly("all", "spotbugs", "spotbugs.new-fixed", "pmd", "pmd.new-fixed");
        assertThat(charts.get(0).getDisplayName()).isEqualTo(Messages.Warnings_allTools());
        assertThat(charts.get(0).getDefaultSize()).isEqualTo(TileSize.SMALL);
        assertThat(charts.get(0).getUrl()).contains("warnings");
        assertThat(charts.get(0).isVisibleByDefault()).isTrue();
        assertThat(charts.subList(1, charts.size()))
                .allSatisfy(chart -> assertThat(chart.isVisibleByDefault()).isFalse());
        assertThat(charts.get(1).getDefaultSize()).isEqualTo(TileSize.SMALL);
    }

    @Test
    void shouldUseUrlOfWarningsTab() {
        var run = createRun(createAction("spotbugs", "SpotBugs"), createAction("pmd", "PMD"));
        var runTab = mock(RunTab.class);
        when(runTab.getUrlName()).thenReturn("analysis");
        when(run.getAction(RunTab.class)).thenReturn(runTab);

        var charts = new WarningsTrendChartProvider().createCharts(run);

        assertThat(charts).allSatisfy(chart -> assertThat(chart.getUrl()).contains("analysis"));
    }

    @Test
    void shouldLinkToToolsWithoutWarningsTab() {
        var actions = List.of(createAction("spotbugs", "SpotBugs"), createAction("pmd", "PMD"));
        Run<?, ?> run = mock(Run.class);
        when(run.getActions(ResultAction.class)).thenReturn(actions);

        var charts = new WarningsTrendChartProvider().createCharts(run);

        assertThat(charts.get(0).getUrl()).isEmpty();
        assertThat(charts.get(1).getUrl()).contains("spotbugs");
        assertThat(charts.get(2).getUrl()).contains("spotbugs");
        assertThat(charts.get(3).getUrl()).contains("pmd");
    }

    private Run<?, ?> createRun(final ResultAction... actions) {
        Run<?, ?> run = mock(Run.class);
        when(run.getActions(ResultAction.class)).thenReturn(List.of(actions));
        var runTab = mock(RunTab.class);
        when(runTab.getUrlName()).thenReturn("warnings");
        when(run.getAction(RunTab.class)).thenReturn(runTab);
        return run;
    }

    private ResultAction createAction(final String id, final String name) {
        var action = mock(ResultAction.class);
        when(action.getId()).thenReturn(id);
        var labelProvider = mock(StaticAnalysisLabelProvider.class);
        when(labelProvider.getName()).thenReturn(name);
        when(action.getLabelProvider()).thenReturn(labelProvider);
        when(action.getUrlName()).thenReturn(id);
        return action;
    }
}
