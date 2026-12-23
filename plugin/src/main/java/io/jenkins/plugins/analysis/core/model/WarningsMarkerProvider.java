package io.jenkins.plugins.analysis.core.model;

import hudson.Extension;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.SourceModel.ToolIssue;
import io.jenkins.plugins.analysis.core.util.AffectedFilesResolver;
import io.jenkins.plugins.prism.SourceFile;
import io.jenkins.plugins.prism.SourceMarkerProvider;
import io.jenkins.plugins.prism.SourceMarkers;

/**
 * Provides the markers of the new and outstanding issues of all tools for the source code views of other plugins. Fixed
 * issues are not shown, since they are not part of the source code of the build anymore.
 *
 * @author Ullrich Hafner
 */
@Extension
public class WarningsMarkerProvider extends SourceMarkerProvider {
    static final String ID = "warnings";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.WarningsMarkerProvider_Name();
    }

    @Override
    public SourceMarkers createMarkers(final Run<?, ?> run, final SourceFile file) {
        var markerFactory = new IssueMarkerFactory();
        var markers = run.getActions(ResultAction.class).stream()
                .flatMap(action -> ToolIssue.currentIssues(
                        action, issue -> AffectedFilesResolver.isAffectedFile(run, issue, file)))
                .map(toolIssue -> markerFactory.create(run, toolIssue))
                .toList();
        return new SourceMarkers(markers);
    }
}
