package io.jenkins.plugins.analysis.warnings.tasks;

import edu.hm.hafner.analysis.IssueBuilder;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.analysis.Severity;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import io.jenkins.plugins.analysis.core.util.LocalizedSeverity;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.charset.UnmappableCharacterException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

/**
 * Scans a given input stream for open tasks.
 *
 * @author Ullrich Hafner
 */
class TaskScanner {
    private static final String WORD_BOUNDARY = "\\b";
    private static final int TASK_EXPRESSION_GROUPS = 2;
    private static final Pattern INVALID = Pattern.compile("");

    /** The regular expression patterns to be used to scan the files. One pattern per priority. */
    private final Map<Severity, Pattern> patterns = new HashMap<>();

    private final boolean isUppercase;

    private boolean isPatternInvalid;

    @SuppressWarnings("PMD.AvoidStringBufferField")
    private final StringBuilder errors = new StringBuilder();

    /** Determines whether the tags are case-sensitive or not. */
    enum CaseMode {
        /** Tags are not case-sensitive. */
        IGNORE_CASE,
        /** Tags are case-sensitive. */
        CASE_SENSITIVE
    }

    /** Determines whether tags are plain strings or regular expressions. */
    enum MatcherMode {
        /** Tags are interpreted as plain string. */
        STRING_MATCH,
        /** Tags are interpreted as regular expression. */
        REGEXP_MATCH
    }

    /**
     * Creates a new instance of {@link TaskScanner}.
     *
     * @param highTags
     *         tag identifiers indicating tasks with high severity
     * @param normalTags
     *         tag identifiers indicating tasks with normal severity
     * @param lowTags
     *         tag identifiers indicating low priority
     * @param caseMode
     *         if the case should be ignored during matching
     * @param matcherMode
     *         if tag identifiers should be treated as regular expression
     */
    TaskScanner(
            @CheckForNull final String highTags,
            @CheckForNull final String normalTags,
            @CheckForNull final String lowTags,
            final CaseMode caseMode,
            final MatcherMode matcherMode) {
        isUppercase = caseMode == CaseMode.IGNORE_CASE;
        addPattern(Severity.WARNING_HIGH, highTags, caseMode, matcherMode);
        addPattern(Severity.WARNING_NORMAL, normalTags, caseMode, matcherMode);
        addPattern(Severity.WARNING_LOW, lowTags, caseMode, matcherMode);
    }

    private void addPattern(
            final Severity severity,
            @CheckForNull final String tags,
            final CaseMode caseMode,
            final MatcherMode matcherMode) {
        if (StringUtils.isNotBlank(tags)
                && (matcherMode == MatcherMode.REGEXP_MATCH || StringUtils.isNotBlank(StringUtils.remove(tags, ',')))) {
            var pattern = compile(tags, caseMode, matcherMode);
            patterns.put(severity, pattern);
            if (matcherMode == MatcherMode.REGEXP_MATCH) {
                validateTaskExpression(pattern);
            }
        }
    }

    private void validateTaskExpression(final Pattern pattern) {
        if (pattern != INVALID && pattern.matcher("").groupCount() != TASK_EXPRESSION_GROUPS) {
            isPatternInvalid = true;
            errors.append("Task regular expressions must contain exactly two capturing groups: '%s'%n"
                    .formatted(pattern.pattern()));
        }
    }

    String getTaskTags() {
        if (isPatternInvalid) {
            return "Invalid patterns detected:\n" + getErrors();
        } else if (patterns.isEmpty()) {
            return "No task tags have been defined. Configuration Error?\n";
        } else {
            var builder = new StringBuilder("Using the following tasks patterns:\n");
            for (Severity severity : Severity.getPredefinedValues()) {
                if (patterns.containsKey(severity)) {
                    builder.append("-> %s: %s%n"
                            .formatted(LocalizedSeverity.getLocalizedString(severity), patterns.get(severity)));
                }
            }
            return builder.toString();
        }
    }

    /**
     * Returns whether one of the tag patterns is invalid.
     *
     * @return {@code true} if one of the tag patterns is invalid, {@code false} if everything is fine
     */
    boolean isInvalidPattern() {
        return isPatternInvalid;
    }

    /**
     * Returns all error messages that have been reported during the pattern evaluation.
     *
     * @return the error messages
     */
    String getErrors() {
        return errors.toString();
    }

    /**
     * Compiles a regular expression pattern to scan for tag identifiers.
     *
     * @param tagIdentifiers
     *         the identifiers to scan for
     * @param caseMode
     *         specifies if case should be ignored
     * @param matcherMode
     *         if tag identifiers should be treated as regular expression
     *
     * @return the compiled pattern
     */
    private Pattern compile(final String tagIdentifiers, final CaseMode caseMode, final MatcherMode matcherMode) {
        try {
            var regex = matcherMode == MatcherMode.REGEXP_MATCH ? tagIdentifiers : buildTagRegex(tagIdentifiers);
            return Pattern.compile(regex, getFlags(caseMode, matcherMode));
        } catch (PatternSyntaxException exception) {
            isPatternInvalid = true;
            errors.append("Specified pattern is an invalid regular expression: '%s': '%s'%n"
                    .formatted(tagIdentifiers, exception.getMessage()));

            return INVALID;
        }
    }

    private int getFlags(final CaseMode caseMode, final MatcherMode matcherMode) {
        int flags = 0;
        if (caseMode == CaseMode.IGNORE_CASE) {
            flags |= Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        }
        if (matcherMode == MatcherMode.STRING_MATCH) {
            flags |= Pattern.UNICODE_CHARACTER_CLASS; // otherwise, \b detects ASCII characters only
        }
        return flags;
    }

    private String buildTagRegex(final String tagIdentifiers) {
        List<String> regexps = new ArrayList<>();
        for (String tag : splitTags(tagIdentifiers)) {
            var trimmed = tag.trim();
            if (StringUtils.isNotBlank(trimmed)) {
                var actual = new StringBuilder();
                if (Character.isLetterOrDigit(trimmed.charAt(0))) {
                    actual.append(WORD_BOUNDARY);
                }
                actual.append(Pattern.quote(trimmed));
                if (Character.isLetterOrDigit(trimmed.charAt(trimmed.length() - 1))) {
                    actual.append(WORD_BOUNDARY);
                }
                regexps.add(actual.toString());
            }
        }

        return "^.*(" + StringUtils.join(regexps.iterator(), "|") + ")(.*)$";
    }

    private String[] splitTags(final String tagIdentifiers) {
        if (tagIdentifiers.indexOf(',') == -1) {
            return new String[] {tagIdentifiers};
        } else {
            return StringUtils.split(tagIdentifiers, ",");
        }
    }

    /**
     * Scans the specified file for open tasks.
     *
     * @param file
     *         the file to scan
     * @param charset
     *         encoding of the file
     *
     * @return the open tasks
     */
    Report scan(final Path file, final Charset charset) {
        try (Stream<String> lines = Files.lines(file, charset);
                IssueBuilder issueBuilder = new IssueBuilder()) {
            return scanTasks(lines.iterator(), issueBuilder.setFileName(file.toString()));
        } catch (IOException | UncheckedIOException exception) {
            var report = new Report();
            var cause = exception.getCause();
            if (cause instanceof MalformedInputException || cause instanceof UnmappableCharacterException) {
                report.logError("Can't read source file '%s', defined encoding '%s' seems to be wrong", file, charset);
            } else {
                report.logException(exception, "Exception while reading the source code file '%s':", file);
            }

            return report;
        }
    }

    /**
     * Scans the specified source code lines for open tasks.
     *
     * @param lines
     *         the source code lines
     * @param builder
     *         the builder to create issue instances
     *
     * @return the open tasks
     */
    Report scanTasks(final Iterator<String> lines, final IssueBuilder builder) {
        var report = new Report();

        if (isPatternInvalid) {
            report.logError("%s", errors.toString());
            return report;
        }

        var inIgnoreSection = new IgnoreSection();

        for (int lineNumber = 1; lines.hasNext(); lineNumber++) {
            var line = lines.next();

            if (inIgnoreSection.matches(line)) {
                continue;
            }

            for (Severity severity : Severity.getPredefinedValues()) {
                if (patterns.containsKey(severity)) {
                    createTask(builder, report, lineNumber, line, severity);
                }
            }
        }
        return report;
    }

    private void createTask(
            final IssueBuilder builder,
            final Report report,
            final int lineNumber,
            final String line,
            final Severity severity) {
        var matcher = patterns.get(severity).matcher(line);
        if (matcher.matches() && matcher.groupCount() == TASK_EXPRESSION_GROUPS) {
            var message = StringUtils.defaultString(matcher.group(2)).trim();
            builder.setMessage(Strings.CS.removeStart(message, ":").trim());

            String tag = StringUtils.defaultString(matcher.group(1));
            if (isUppercase) {
                builder.setType(StringUtils.upperCase(tag, Locale.ENGLISH));
            } else {
                builder.setType(tag);
            }
            report.add(builder.setSeverity(severity).setLineStart(lineNumber).build());
        }
    }

    private static class IgnoreSection {
        private static final String IGNORE_BEGIN = " task-scanner-ignore-begin";
        private static final String IGNORE_END = " task-scanner-ignore-end";

        private boolean ignore;

        boolean matches(final String line) {
            if (line.contains(IGNORE_BEGIN)) {
                ignore = true;
            } else if (line.contains(IGNORE_END)) {
                ignore = false;
            }

            return ignore;
        }
    }
}
