package io.jenkins.plugins.analysis.core.model;

import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.util.VisibleForTesting;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import hudson.model.Actionable;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.SourceModel.ToolIssue;
import io.jenkins.plugins.analysis.core.util.BuildFolderFacade;
import io.jenkins.plugins.util.QualityGateStatus;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import jenkins.management.Badge;
import jenkins.model.Tab;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.HttpResponse;
import org.kohsuke.stapler.HttpResponses;
import org.kohsuke.stapler.verb.GET;

/**
 * Defines the Warnings tab for a run.
 */
@SuppressWarnings({
    "checkstyle:ClassDataAbstractionCoupling",
    "checkstyle:ClassFanOutComplexity",
    "PMD.CouplingBetweenObjects"
})
public class RunTab extends Tab {
    static final String URL = "warnings";
    static final String ICON = "symbol-warning-outline plugin-ionicons-api";
    private static final String SOURCE_LINK_PREFIX = "source.";

    private final NewBuildPageFacade newBuildPage;
    private final BuildFolderFacade buildFolder;

    /**
     * Constructs a new {@link RunTab}.
     * @param object the run to construct the tab for
     */
    public RunTab(final Actionable object) {
        this(object, new NewBuildPageFacade(), new BuildFolderFacade());
    }

    /**
     * Constructs a new {@link RunTab} with a custom facade for the experimental flag of the new build page.
     *
     * @param object
     *         the run to construct the tab for
     * @param newBuildPage
     *         the facade that determines whether the new build page is enabled
     * @param buildFolder
     *         the facade to read the affected files from the build folder
     */
    @VisibleForTesting
    RunTab(final Actionable object, final NewBuildPageFacade newBuildPage, final BuildFolderFacade buildFolder) {
        super(object);

        this.newBuildPage = newBuildPage;
        this.buildFolder = buildFolder;
    }

    @Override
    public String getIconFileName() {
        if (getObject().getActions(ResultAction.class).isEmpty()) {
            return null;
        }

        return ICON;
    }

    @Override
    public String getDisplayName() {
        return "Warnings";
    }

    @Override
    public String getUrlName() {
        return URL;
    }

    /**
     * Returns the badge of the Warnings tab. If at least one quality gate has been missed, the badge shows the number
     * of missed quality gates (as danger if a quality gate failed the step or the build, otherwise as warning).
     * Otherwise, the badge shows the number of new warnings. If there are no new warnings, no badge is shown.
     *
     * @return the badge, or {@code null} if no badge should be shown (as required by the Jenkins API)
     */
    @Override
    @CheckForNull
    public Badge getBadge() {
        var overview = getOverview();

        int missedQualityGates = overview.getMissedQualityGatesSize();
        if (missedQualityGates > 0) {
            var status = overview.getQualityGateStatus();
            return new Badge(
                    String.valueOf(missedQualityGates),
                    Messages.RunTab_Badge_QualityGates(missedQualityGates),
                    status == QualityGateStatus.ERROR || status == QualityGateStatus.FAILED
                            ? Badge.Severity.DANGER
                            : Badge.Severity.WARNING);
        }

        int newWarnings = overview.getNewSize();
        if (newWarnings > 0) {
            return new Badge(
                    String.valueOf(newWarnings),
                    Messages.RunTab_Badge_NewWarnings(newWarnings),
                    Badge.Severity.WARNING);
        }

        return null;
    }

    /**
     * Generates the widget for the build page.
     *
     * @return the widget
     */
    public Widget getWidget() {
        return new Widget(getOverview());
    }

    /**
     * The list of warning actions belonging to a run.
     * @return the list of ordered warning actions, sorted by warning count, then alphabetized.
     */
    @Restricted(NoExternalUse.class)
    public List<ResultAction> getWarningActions() {
        return getObject().getActions(ResultAction.class).stream()
                .sorted(Comparator.comparingInt(
                                (ResultAction a) -> a.getResult().getTotalSize())
                        .reversed()
                        .thenComparing(ResultAction::getDisplayName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Returns the model of the overview page that summarizes the results of all warning actions. Stapler resolves
     * this getter before {@link #getDynamic(String)}, so the URL {@code warnings/overview} always shows the overview.
     *
     * @return the overview model
     */
    @Restricted(NoExternalUse.class)
    public OverviewModel getOverview() {
        return new OverviewModel(getObject(), getWarningActions());
    }

    /**
     * Returns the model of the trend page that shows the trend of the results of all warning actions (or of a
     * single action). Stapler resolves this getter before {@link #getDynamic(String)}, so the URL
     * {@code warnings/trend} always shows the trend.
     *
     * @return the trend model
     */
    @Restricted(NoExternalUse.class)
    public TrendModel getTrend() {
        return new TrendModel(getObject(), getWarningActions());
    }

    /**
     * Returns whether the trend of the results can be shown. A trend needs at least two builds with results. The same
     * history is used as in the default chart of the {@link TrendModel}: the results of all tools, or the results of
     * the tool if there is only one tool.
     *
     * @return {@code true} if the trend can be shown, {@code false} otherwise
     */
    @Restricted(NoExternalUse.class)
    public boolean hasTrend() {
        var actions = getWarningActions();
        if (actions.size() == 1) {
            return actions.get(0).createBuildHistory().hasMultipleResults();
        }
        return getObject() instanceof Run<?, ?> run && new CompositeBuildResultsIterable(run).hasMultipleResults();
    }

    /**
     * Returns the model of the issues page that shows the issues of all warning actions in a table. Stapler
     * resolves this getter before {@link #getDynamic(String)}, so the URL {@code warnings/table} always shows the
     * issues.
     *
     * @return the issues model
     */
    @Restricted(NoExternalUse.class)
    public IssuesPageModel getTable() {
        return new IssuesPageModel(getObject(), getWarningActions());
    }

    /**
     * Returns the model of the hotspots page that shows the files (or other properties) with the most issues of all
     * warning actions. Stapler resolves this getter before {@link #getDynamic(String)}, so the URL
     * {@code warnings/hotspots} always shows the hotspots.
     *
     * @return the hotspots model
     */
    @Restricted(NoExternalUse.class)
    public HotspotsModel getHotspots() {
        return new HotspotsModel(getObject(), getWarningActions());
    }

    /**
     * Returns the model of the treemap page that shows the modules, packages, and files with issues of all warning
     * actions. Stapler resolves this getter before {@link #getDynamic(String)}, so the URL {@code warnings/treemap}
     * always shows the treemap.
     *
     * @return the treemap model
     */
    @Restricted(NoExternalUse.class)
    public TreeMapModel getTreemap() {
        return new TreeMapModel(getObject(), getWarningActions());
    }

    /**
     * Returns the model of the log page that shows the error and information messages of all warning actions.
     * Stapler resolves this getter before {@link #getDynamic(String)}, so the URL {@code warnings/log} always shows
     * the log messages.
     *
     * @return the log model
     */
    @Restricted(NoExternalUse.class)
    public LogModel getLog() {
        return new LogModel(getObject(), getWarningActions());
    }

    /**
     * Returns the model of the help page that explains the terms used on the other pages of the tab. Stapler resolves
     * this getter before {@link #getDynamic(String)}, so the URL {@code warnings/help} always shows the help.
     *
     * @return the help model
     */
    @Restricted(NoExternalUse.class)
    public HelpModel getHelp() {
        return new HelpModel(getObject());
    }

    /**
     * Creates the model of the remote API page that lists the endpoints of the remote API of all warning actions.
     * The URL {@code warnings/remote-api} contains a hyphen, so it cannot be resolved by a getter: it is resolved by
     * {@link #getDynamic(String)}.
     *
     * @return the remote API model
     */
    RemoteApiModel createRemoteApi() {
        return new RemoteApiModel(getObject(), getWarningActions());
    }

    /**
     * Redirects to the overview page if the new build page is enabled. The redirect target is derived from the URL of
     * the run (and not from the request), and it is resolved via the context path, so it always points to the
     * overview page of this run, independent of whether the request URL ends with a slash.
     *
     * @return the redirect to the overview page, or a 404 error if the new build page is disabled
     */
    @GET
    public HttpResponse doIndex() {
        if (newBuildPage.isEnabled() && getObject() instanceof Run<?, ?> run) {
            return HttpResponses.redirectViaContextPath(run.getUrl() + URL + "/" + OverviewModel.URL);
        }

        return HttpResponses.errorWithoutStack(
                HttpServletResponse.SC_NOT_FOUND, "This page requires the new build page UI to be enabled");
    }

    /**
     * Renders the affected file of an issue. This is required for the links to the affected files on the issues page
     * (see {@link IssuesPageModel}): these links are relative to the URL of the tab and do not contain the tool that
     * reported the issue. The affected file is shown on a page of the tab (see {@link SourceModel}), together with
     * all issues of the same file. Issues that reference the console log are shown in an excerpt of the console log.
     *
     * <p>
     * The links to the affected files of fixed issues are resolved as well: these files are part of the reference
     * build, so the source code of the reference build is shown, together with all fixed issues of the same file.
     * </p>
     *
     * <p>
     * If the run has no such issue, the request is redirected to the issues page of the run, see
     * {@link IssuesTableRedirect}. This is required for the previous and next build links of a source code page: the
     * IDs of the issues are different in every build, so these links usually point to issues that do not exist in
     * the target build.
     * </p>
     *
     * <p>
     * Additionally, the URL {@code remote-api} is resolved to the remote API page, see {@link #createRemoteApi()}.
     * </p>
     *
     * @param name
     *         the link to the affected file of an issue, or {@code remote-api}
     *
     * @return the view that shows the affected file, the redirect to the issues page, or the remote API page
     * @throws NoSuchElementException
     *         if the name is neither a link to the affected file of an issue nor {@code remote-api}
     */
    public Object getDynamic(final String name) {
        if (RemoteApiModel.URL.equals(name)) {
            return createRemoteApi();
        }
        return getSourceView(name);
    }

    private Object getSourceView(final String name) {
        if (name.startsWith(SOURCE_LINK_PREFIX) && getObject() instanceof Run<?, ?> run) {
            var actions = getWarningActions();
            for (ResultAction action : actions) {
                var issue = findIssue(action.getResult().getIssues(), name);
                if (issue.isPresent()) {
                    return createSourceView(run, action, issue.get(), actions);
                }
            }
            for (ResultAction action : actions) {
                var issue = findIssue(action.getResult().getFixedIssues(), name);
                var reference = findReferenceAction(action);
                if (issue.isPresent() && reference.isPresent()) {
                    return createFixedSourceView(run, action, reference.get(), issue.get());
                }
            }
            return new IssuesTableRedirect(run);
        }

        throw new NoSuchElementException("No warnings found for name '" + name + "' and " + getObject());
    }

    private Object createSourceView(
            final Run<?, ?> run, final ResultAction action, final Issue issue, final List<ResultAction> actions) {
        var issuesOfFile = actions.stream()
                .flatMap(toolAction -> ToolIssue.currentIssues(toolAction, other -> isInSameFile(other, issue)))
                .toList();
        return new SourceModel(run, run, issue, issuesOfFile, action.getSourceEncoding(), buildFolder);
    }

    private Object createFixedSourceView(
            final Run<?, ?> run, final ResultAction action, final ResultAction reference, final Issue issue) {
        var fixedIssuesOfFile = action.getResult().getFixedIssues().stream()
                .filter(fixed -> isInSameFile(fixed, issue))
                .map(fixed -> ToolIssue.fixed(fixed, reference))
                .toList();
        return new SourceModel(
                run, reference.getOwner(), issue, fixedIssuesOfFile, reference.getSourceEncoding(), buildFolder);
    }

    private boolean isInSameFile(final Issue other, final Issue issue) {
        return other.getFileName().equals(issue.getFileName());
    }

    private Optional<Issue> findIssue(final Report issues, final String sourceLink) {
        return issues.stream()
                .filter(issue -> (SOURCE_LINK_PREFIX + issue.getId()).equals(sourceLink))
                .findFirst();
    }

    private Optional<ResultAction> findReferenceAction(final ResultAction action) {
        return action.getResult()
                .getReferenceBuild()
                .flatMap(reference -> reference.getActions(ResultAction.class).stream()
                        .filter(referenceAction -> referenceAction.getId().equals(action.getId()))
                        .findFirst());
    }

    /**
     * Redirects all requests to the issues page of the run. Stapler does not render an {@link HttpResponse} that is
     * returned by {@link #getDynamic(String)}, it resolves the remaining URL on that object. So the redirect needs to
     * be part of a web method that Stapler invokes for any remaining URL (similar to {@code Run.RedirectUp} in core).
     * The redirect target is derived from the URL of the run (and not from the request), and it is resolved via the
     * context path, so it is independent of whether the request URL ends with a slash.
     */
    public static final class IssuesTableRedirect {
        private final String runUrl;

        IssuesTableRedirect(final Run<?, ?> run) {
            runUrl = run.getUrl();
        }

        /**
         * Redirects any URL below this object to the issues page of the run.
         *
         * @return the redirect to the issues page
         */
        public HttpResponse doDynamic() {
            return HttpResponses.redirectViaContextPath(runUrl + URL + "/" + IssuesPageModel.URL);
        }
    }
}
