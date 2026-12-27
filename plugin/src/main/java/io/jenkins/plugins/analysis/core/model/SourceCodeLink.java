package io.jenkins.plugins.analysis.core.model;

import edu.hm.hafner.analysis.Issue;
import io.jenkins.plugins.analysis.core.model.HotspotsModel.Baseline;
import org.apache.commons.lang3.StringUtils;

/**
 * Creates the link to the source code of a file with all of its issues. The filters of the source code view are set by
 * the query of the URL (all issues, all severities, and the selected baseline). The issue with the highest severity is
 * selected.
 *
 * @author Ullrich Hafner
 */
class SourceCodeLink {
    private static final String SOURCE_URL = "../table/source.";

    private final Baseline baseline;
    private String url = StringUtils.EMPTY;
    private int linkedSeverity = SeverityLegend.size(); // index in the legend: the lower, the more severe

    /**
     * Creates a new link that is empty until the first issue has been added.
     *
     * @param baseline
     *         the baseline of the issues that should be shown in the source code view
     */
    SourceCodeLink(final Baseline baseline) {
        this.baseline = baseline;
    }

    /**
     * Adds an issue of the file.
     *
     * @param issue
     *         the issue
     */
    void add(final Issue issue) {
        int severity = SeverityLegend.indexOf(issue.getSeverity());
        if (severity < linkedSeverity) {
            url = SOURCE_URL + issue.getId() + "/?show=all&severity=low&baseline=" + baseline.getId();
            linkedSeverity = severity;
        }
    }

    /**
     * Returns the URL of the source code, relative to a page of the Warnings tab (e.g., the hotspots page).
     *
     * @return the URL, or an empty string if there are no issues
     */
    String getUrl() {
        return url;
    }
}
