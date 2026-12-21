package io.jenkins.plugins.analysis.core.util;

import hudson.model.Run;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Navigates from the current results to the same results of any other build of the same job.
 *
 * @author Ullrich Hafner
 */
public class BuildResultNavigator {
    private static final String SLASH = "/";

    /**
     * Navigates from the current results to the same results of any other build of the same job.
     *
     * @param currentBuild
     *         the current build that owns the view results
     * @param viewUrl
     *         the absolute URL to the view results
     * @param resultId
     *         the ID of the static analysis results
     * @param selectedBuildNumber
     *         the selected build to open the new results for
     *
     * @return the URL to the results if possible
     */
    public Optional<String> getSameUrlForOtherBuild(
            final Run<?, ?> currentBuild,
            final String viewUrl,
            final String resultId,
            final String selectedBuildNumber) {
        try {
            return getSameUrlForOtherBuild(currentBuild, viewUrl, resultId, Integer.parseInt(selectedBuildNumber));
        } catch (NumberFormatException exception) {
            // ignore
        }
        return Optional.empty();
    }

    /**
     * Navigates from the current results to the same results of any other build of the same job.
     *
     * @param currentBuild
     *         the current build that owns the view results
     * @param viewUrl
     *         the absolute URL to the view results
     * @param resultId
     *         the ID of the static analysis results
     * @param selectedBuildNumber
     *         the selected build to open the new results for
     *
     * @return the URL to the results if possible
     */
    public Optional<String> getSameUrlForOtherBuild(
            final Run<?, ?> currentBuild, final String viewUrl, final String resultId, final int selectedBuildNumber) {
        var job = currentBuild.getParent();
        if (job.getBuildByNumber(selectedBuildNumber) == null) {
            return Optional.empty();
        }

        var path = viewUrl.split("[?#]", 2)[0];
        // The context path may contain the same job name. Preserve any folder views before the job.
        var jobPath = SLASH + job.getShortUrl();
        int jobStart = path.lastIndexOf(jobPath);
        if (jobStart < 0) {
            return Optional.empty();
        }

        int buildStart = jobStart + jobPath.length();
        var result = Pattern.compile("([^/]+)/" + Pattern.quote(resultId) + "(?:/|$)")
                .matcher(path)
                .region(buildStart, path.length());
        if (result.lookingAt()) {
            var build = result.group(1);
            if (build.equals(String.valueOf(currentBuild.getNumber()))
                    || job.getPermalinks().get(build) != null) {
                return Optional.of(path.substring(0, buildStart) + selectedBuildNumber + SLASH + resultId);
            }
        }
        return Optional.empty();
    }
}
