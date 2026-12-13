package io.jenkins.plugins.analysis.core.metrics;

import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.analysis.Severity;
import edu.hm.hafner.coverage.FileNode;
import edu.hm.hafner.coverage.Metric;
import edu.hm.hafner.coverage.ModuleNode;
import edu.hm.hafner.coverage.Node;
import edu.hm.hafner.coverage.Value;
import edu.hm.hafner.util.FilteredLog;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.AnalysisResult;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import io.jenkins.plugins.metrics.model.MetricsProvider;
import io.jenkins.plugins.metrics.model.PathNormalizer;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.jenkinsci.plugins.variant.OptionalExtension;

/**
 * Provides the metrics of the warnings plugin: the number of warnings and errors of each file. The issues of all static
 * analysis results of a build are summed up. If the issues of a file report a package (e.g., the Java package of the
 * file), then the file is part of a package node with this name.
 *
 * @author Ullrich Hafner
 */
@OptionalExtension(requirePlugins = "metrics-aggregation")
public class WarningsMetricsProvider extends MetricsProvider {
    static final String ID = "warnings";

    private static final String UNDEFINED = "-";

    private final PathNormalizer normalizer = new PathNormalizer();

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.Warnings_displayName();
    }

    @Override
    public Set<Metric> getProvidedMetrics() {
        return EnumSet.of(Metric.WARNINGS, Metric.ERRORS);
    }

    @Override
    public Node createTree(final Run<?, ?> run, final FilteredLog log) {
        var issuesByFile = run.getActions(ResultAction.class).stream()
                .map(ResultAction::getResult)
                .map(AnalysisResult::getIssues)
                .flatMap(Report::stream)
                .filter(issue -> !UNDEFINED.equals(issue.getFileName()))
                .collect(Collectors.groupingBy(this::getRelativePath, TreeMap::new, Collectors.toList()));

        var root = new ModuleNode(getDisplayName());
        issuesByFile.forEach((path, issues) -> getPackageName(issues)
                .map(root::findOrCreatePackageNode)
                .map(Node.class::cast)
                .orElse(root)
                .addChild(createFile(path, issues)));
        return root;
    }

    // The parsers of some tools do not report a package, so the first issue with a package wins
    private Optional<String> getPackageName(final List<Issue> issues) {
        return issues.stream()
                .map(Issue::getPackageName)
                .filter(StringUtils::isNotBlank)
                .filter(name -> !UNDEFINED.equals(name))
                .findFirst();
    }

    private String getRelativePath(final Issue issue) {
        return normalizer.relativize(issue.getAbsolutePath(), issue.getPath());
    }

    private FileNode createFile(final String path, final List<Issue> issues) {
        var file = new FileNode(normalizer.getFileName(path), path);

        int errors = (int) issues.stream()
                .filter(issue -> issue.getSeverity().equals(Severity.ERROR))
                .count();
        file.addValue(new Value(Metric.WARNINGS, issues.size() - errors));
        if (errors > 0) {
            file.addValue(new Value(Metric.ERRORS, errors));
        }
        return file;
    }
}
