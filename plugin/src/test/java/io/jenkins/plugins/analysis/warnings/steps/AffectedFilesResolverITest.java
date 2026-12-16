package io.jenkins.plugins.analysis.warnings.steps;

import static org.assertj.core.api.Assertions.*;

import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.Severity;
import hudson.model.FreeStyleProject;
import hudson.model.Result;
import hudson.model.Run;
import io.jenkins.plugins.analysis.core.model.AnalysisResult;
import io.jenkins.plugins.analysis.core.model.IssuesModel.IssuesRow;
import io.jenkins.plugins.analysis.core.model.ResultAction;
import io.jenkins.plugins.analysis.core.steps.IssuesRecorder;
import io.jenkins.plugins.analysis.core.testutil.IntegrationTestWithJenkinsPerSuite;
import io.jenkins.plugins.analysis.core.util.AffectedFilesResolver;
import io.jenkins.plugins.analysis.core.util.BuildFolderFacade;
import io.jenkins.plugins.analysis.warnings.Eclipse;
import io.jenkins.plugins.analysis.warnings.Gcc4;
import io.jenkins.plugins.analysis.warnings.Java;
import io.jenkins.plugins.forensics.reference.SimpleReferenceRecorder;
import io.jenkins.plugins.prism.PermittedSourceCodeDirectory;
import io.jenkins.plugins.prism.PrismConfiguration;
import io.jenkins.plugins.prism.SourceCodeDirectory;
import io.jenkins.plugins.prism.SourceCodeRetention;
import io.jenkins.plugins.prism.SourceStore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for the class {@link AffectedFilesResolver}.
 *
 * @author Deniz Mardin
 * @author Frank Christian Geyer
 * @author Andreas Riepl
 * @author Oliver Scholz
 */
class AffectedFilesResolverITest extends IntegrationTestWithJenkinsPerSuite {
    private static final String FOLDER = "affected-files";
    private static final String SOURCE_AFFECTED_FILE = FOLDER + "/Main.java";
    private static final String ECLIPSE_REPORT = FOLDER + "/eclipseOneAffectedAndThreeNotExistingFiles.txt";
    private static final String ECLIPSE_REPORT_ONE_AFFECTED_AFFECTED_FILE = FOLDER + "/eclipseOneAffectedFile.txt";
    private static final int ROW_NUMBER_ACTUAL_AFFECTED_FILE = 0;
    private static final String COPY_FILES = "source code files for 'warnings:";
    private static final String INITIAL_JAVA_REPORT = FOLDER + "/javalog-1.txt";
    private static final String MODIFIED_JAVA_REPORT = FOLDER + "/javalog-2.txt";
    private static final String INITIAL_JAVA_FINGERPRINT_SOURCE_FILE =
            FOLDER + "/FingerprintTestWithoutModification.java";
    private static final String MODIFIED_JAVA_FINGERPRINT_SOURCE_FILE =
            FOLDER + "/FingerprintTestWithModification.java";

    /**
     * Verifies that the affected source code is copied and shown in the source code view. If the file is deleted in the
     * build folder, then the link to open the file disappears.
     */
    @Test
    void shouldShowNoLinkIfSourceCodeHasBeenDeleted() {
        var project = createEclipseProject();
        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        var row = getIssuesModel(result, ROW_NUMBER_ACTUAL_AFFECTED_FILE);
        assertThat(row.getFileName().getDisplay()).contains("<a href=").contains("Main.java:3");

        deleteAffectedFilesInBuildFolder(result);

        row = getIssuesModel(result, ROW_NUMBER_ACTUAL_AFFECTED_FILE);
        assertThat(row.getFileName().getDisplay()).isEqualTo("Main.java:3");
    }

    private FreeStyleProject createEclipseProject() {
        var project = getJobWithWorkspaceFiles();
        enableEclipseWarnings(project);
        return project;
    }

    private IssuesRecorder enableEclipseWarnings(final FreeStyleProject project) {
        return enableWarnings(project, createTool(new Eclipse(), "**/*.txt"));
    }

    private FreeStyleProject getJobWithWorkspaceFiles() {
        var job = createFreeStyleProject();
        copyMultipleFilesToWorkspace(job, ECLIPSE_REPORT, SOURCE_AFFECTED_FILE);
        return job;
    }

    /**
     * Verifies that the affected source code is copied and shown in the source code view. If the file is made
     * unreadable in the build folder, then the link to open the file disappears.
     */
    @Test
    void shouldShowNoLinkIfSourceCodeHasBeenMadeUnreadable() {
        var project = createEclipseProject();
        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        var row = getIssuesModel(result, ROW_NUMBER_ACTUAL_AFFECTED_FILE);
        assertThat(row.getFileName().getDisplay()).contains("<a href=").contains("Main.java:3");

        makeAffectedFilesInBuildFolderUnreadable(result);

        row = getIssuesModel(result, ROW_NUMBER_ACTUAL_AFFECTED_FILE);
        assertThat(row.getFileName().getDisplay()).isEqualTo("Main.java:3");
    }

    private void makeAffectedFilesInBuildFolderUnreadable(final AnalysisResult result) {
        getStoredFiles(result).forEach(this::makeFileUnreadable);
    }

    private Issue getIssueWithSource(final AnalysisResult result) {
        return result.getIssues().stream()
                .filter(issue -> issue.getFileName().endsWith("Main.java"))
                .findFirst()
                .orElseThrow(NoSuchElementException::new);
    }

    private void deleteAffectedFilesInBuildFolder(final AnalysisResult result) {
        for (Path file : getStoredFiles(result)) {
            try {
                Files.delete(file);
            } catch (IOException exception) {
                throw new AssertionError(exception);
            }
        }
    }

    private List<Path> getStoredFiles(final AnalysisResult result) {
        var folder = result.getOwner().getRootDir().toPath().resolve(SourceStore.FOLDER);
        try (var files = Files.list(folder)) {
            var stored = files.filter(file -> file.toString().endsWith(".gz")).toList();
            assertThat(stored).isNotEmpty();
            return stored;
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    /**
     * Verifies that the copied affected file is part of the source store of the build.
     *
     * @throws IOException
     *         if the files could not be read
     */
    @Test
    void shouldRetrieveAffectedFilesInBuildFolder() throws IOException {
        var project = createEclipseProject();
        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        var issue = getIssueWithSource(result);
        var store = SourceStore.of(result.getOwner());
        var stored = store.find(issue.getFileName()).orElseThrow(NoSuchElementException::new);
        assertThat(stored.getConsumers()).containsExactly("warnings:eclipse");
        try (var reader = store.openReader(stored)) {
            assertThat(IOUtils.toString(reader))
                    .isEqualTo(Files.readString(Path.of(getSourceAbsolutePath(project)), StandardCharsets.UTF_8));
        }
        assertThat(AffectedFilesResolver.hasAffectedFile(result.getOwner(), issue))
                .isTrue();
    }

    private String getSourceAbsolutePath(final FreeStyleProject project) {
        return getWorkspace(project) + "/" + getBaseName();
    }

    private String getBaseName() {
        return Path.of(SOURCE_AFFECTED_FILE).getFileName().toString();
    }

    /**
     * Verifies that the AffectedFilesResolver produces an I/O error, when the affected files could not be copied.
     */
    @Test
    void shouldGetIoErrorBySearchingForAffectedFiles() {
        var project = createEclipseProject();

        makeFileUnreadable(getSourceAbsolutePath(project));

        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        var consoleLog = getConsoleLog(result);
        assertThat(consoleLog).contains("0 files transferred", "3 not found", "1 skipped");
    }

    /**
     * Verifies that the {@link AffectedFilesResolver} finds only one file in a report with 4 files.
     */
    @Test
    void shouldFindAffectedFilesWhereasThreeFilesAreNotFound() {
        var result = buildEclipseProject(ECLIPSE_REPORT, SOURCE_AFFECTED_FILE);

        assertThat(getConsoleLog(result)).contains("1 files transferred", "3 not found", "0 skipped");
    }

    /**
     * Verifies that a source code file cannot be shown if the file is not in the workspace.
     */
    @Test
    void shouldShowNoFilesOutsideWorkspace() {
        var job = createFreeStyleProject();
        prepareGccLog(job);
        enableWarnings(job, createTool(new Gcc4(), "**/gcc.log"));

        buildAndVerifyFilesResolving(
                job,
                ColumnLink.SHOULD_NOT_HAVE_LINK,
                "0 files transferred",
                "0 not found",
                "1 not permitted",
                "0 skipped");
    }

    /**
     * Verifies that a source code file will be copied from outside the workspace if configured correspondingly.
     */
    @Test
    @org.junitpioneer.jupiter.Issue("JENKINS-55998")
    void shouldShowFileOutsideWorkspaceIfConfigured() {
        var job = createFreeStyleProject();
        prepareGccLog(job);

        var recorder = enableWarnings(job, createTool(new Gcc4(), "**/gcc.log"));
        var buildsFolder = job.getRootDir().getAbsolutePath();
        recorder.setSourceDirectories(
                Arrays.asList(new SourceCodeDirectory(buildsFolder), new SourceCodeDirectory("relative")));

        // First build: copying the affected file is forbidden
        buildAndVerifyFilesResolving(
                job,
                ColumnLink.SHOULD_NOT_HAVE_LINK,
                "0 files transferred",
                "0 not found",
                "1 not permitted",
                "0 skipped");

        // Use source directories of old Warnings plugin configuration
        PrismConfiguration.getInstance()
                .setSourceDirectories(Collections.singletonList(new PermittedSourceCodeDirectory(buildsFolder)));

        // Second build: copying the affected file is permitted
        buildAndVerifyFilesResolving(
                job, ColumnLink.SHOULD_HAVE_LINK, "1 files transferred", "0 not found", "0 not permitted", "0 skipped");

        PrismConfiguration.getInstance().setSourceDirectories(new ArrayList<>());

        // Third build: copying the affected file is forbidden again
        buildAndVerifyFilesResolving(
                job,
                ColumnLink.SHOULD_NOT_HAVE_LINK,
                "0 files transferred",
                "0 not found",
                "1 not permitted",
                "0 skipped");

        PrismConfiguration.getInstance()
                .setSourceDirectories(Collections.singletonList(new PermittedSourceCodeDirectory(buildsFolder)));

        // Fourth build: copying the affected file is permitted again
        buildAndVerifyFilesResolving(
                job, ColumnLink.SHOULD_HAVE_LINK, "1 files transferred", "0 not found", "0 not permitted", "0 skipped");
    }

    @Test
    void shouldDeleteSourceCodeFilesOfPreviousBuilds() throws IOException {
        var job = createFreeStyleProject();
        prepareGccLog(job);

        var recorder = enableWarnings(job, createTool(new Gcc4(), "**/gcc.log"));
        recorder.setSourceCodeRetention(SourceCodeRetention.LAST_BUILD);

        var buildsFolder = job.getRootDir().getAbsolutePath();

        PrismConfiguration.getInstance()
                .setSourceDirectories(Collections.singletonList(new PermittedSourceCodeDirectory(buildsFolder)));

        Run<?, ?> first = buildAndVerifyFilesResolving(
                job, ColumnLink.SHOULD_HAVE_LINK, "1 files transferred", "0 not found", "0 not permitted", "0 skipped");
        var legacyFolder = first.getRootDir().toPath().resolve(AffectedFilesResolver.AFFECTED_FILES_FOLDER_NAME);
        Files.createDirectories(legacyFolder);
        Files.writeString(legacyFolder.resolve("config.xml.zip"), "zipped"); // the folder of older plugin versions

        Run<?, ?> second = buildAndVerifyFilesResolving(
                job, ColumnLink.SHOULD_HAVE_LINK, "1 files transferred", "0 not found", "0 not permitted", "0 skipped");

        verifyResolving(ColumnLink.SHOULD_NOT_HAVE_LINK, getAnalysisResult(first));
        assertThat(getConsoleLog(second))
                .contains("Deleted 1 source code files of build #1", "Deleting source code files of build #1");
        assertThat(legacyFolder).doesNotExist();
    }

    private Run<?, ?> buildAndVerifyFilesResolving(
            final FreeStyleProject job, final ColumnLink columnLink, final String... expectedResolveMessages) {
        var result = scheduleBuildAndAssertStatus(job, Result.SUCCESS);
        assertThat(getConsoleLog(result)).contains(expectedResolveMessages);

        verifyResolving(columnLink, result);

        return result.getOwner();
    }

    private void verifyResolving(final ColumnLink columnLink, final AnalysisResult result) {
        assertThat(result.getIssues()).hasSize(1);

        var firstRow = getIssuesModel(result, 0);
        assertThat(firstRow.getSeverity()).contains(Severity.WARNING_NORMAL.getName());
        if (columnLink == ColumnLink.SHOULD_HAVE_LINK) {
            assertThat(firstRow.getFileName().getDisplay())
                    .startsWith("<a href=\"")
                    .contains("config.xml:451");
        } else {
            assertThat(firstRow.getFileName().getDisplay()).isEqualTo("config.xml:451");
        }

        var issue = result.getIssues().get(0);
        assertThat(issue.getBaseName()).isEqualTo("config.xml");
        assertThat(issue.getLineStart()).isEqualTo(451);
        assertThat(issue.getMessage()).isEqualTo("foo defined but not used");
        assertThat(issue.getSeverity()).isEqualTo(Severity.WARNING_NORMAL);
    }

    private IssuesRow getIssuesModel(final AnalysisResult result, final int rowNumber) {
        var issuesDetail = result.getOwner().getAction(ResultAction.class).getTarget();
        return (IssuesRow) issuesDetail.getTableModel("issues").getRows().get(rowNumber);
    }

    /**
     * Verifies that the affected file is stored and shown using the path that has been resolved in the source
     * directories, even if the workspace contains a file with the same name.
     *
     * @throws IOException
     *         if the files could not be read
     */
    @Test
    void shouldUseResolvedPathIfFileNamesCollide() throws IOException {
        var job = createFreeStyleProject();
        createFilesWithSameName(job);
        var recorder = enableWarnings(job, createTool(new Gcc4(), "**/gcc.log"));
        recorder.setSourceDirectories(List.of(new SourceCodeDirectory("Folder")));

        var result = scheduleBuildAndAssertStatus(job, Result.SUCCESS);

        assertThat(result.getIssues()).hasSize(1);
        var issue = result.getIssues().get(0);
        assertThat(issue.getAbsolutePath()).endsWith("Folder/Test.java");
        try (var reader = new BuildFolderFacade().readFile(result.getOwner(), issue, StandardCharsets.UTF_8)) {
            assertThat(IOUtils.toString(reader)).isEqualTo("// folder\n");
        }
    }

    private void createFilesWithSameName(final FreeStyleProject job) {
        try {
            var workspace = getWorkspace(job);
            workspace.child("Test.java").write("// root\n", StandardCharsets.UTF_8.name());
            workspace.child("Folder/Test.java").write("// folder\n", StandardCharsets.UTF_8.name());
            workspace
                    .child("gcc.log")
                    .write("Test.java:1: warning: foo defined but not used\n", StandardCharsets.UTF_8.name());
        } catch (IOException | InterruptedException exception) {
            throw new AssertionError(exception);
        }
    }

    private void prepareGccLog(final FreeStyleProject job) {
        try {
            var workspace = getWorkspace(job);
            workspace.mkdirs();
            var logMessage = "%s/config.xml:451: warning: foo defined but not used%n".formatted(job.getRootDir());
            Files.write(Path.of(workspace.child("gcc.log").getRemote()), logMessage.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void shouldFindOneAffectedFile() {
        var result = buildEclipseProject(ECLIPSE_REPORT_ONE_AFFECTED_AFFECTED_FILE, SOURCE_AFFECTED_FILE);

        assertThat(getConsoleLog(result)).contains(COPY_FILES, "1 files transferred", "0 not found", "0 skipped");
    }

    @Test
    void shouldSkipStoringOfAffectedFiles() {
        var project = createFreeStyleProject();
        copyMultipleFilesToWorkspace(project, ECLIPSE_REPORT_ONE_AFFECTED_AFFECTED_FILE, SOURCE_AFFECTED_FILE);
        var recorder = enableEclipseWarnings(project);
        recorder.setSourceCodeRetention(SourceCodeRetention.NEVER);

        var result = scheduleBuildAndAssertStatus(project, Result.SUCCESS);

        assertThat(getConsoleLog(result))
                .contains("Skipping the storage of source code files (retention is NEVER)")
                .doesNotContain(COPY_FILES, " files transferred");
        assertThat(result.getOwner().getRootDir().toPath().resolve(SourceStore.FOLDER))
                .doesNotExist();
    }

    @Test
    void shouldProduceDifferentFingerprints() {
        var project = createFreeStyleProject();

        var firstBuildResult = configureBuildForFingerprintTests(
                project, INITIAL_JAVA_REPORT, INITIAL_JAVA_FINGERPRINT_SOURCE_FILE, -1, false);

        var secondBuildResult = configureBuildForFingerprintTests(
                project, MODIFIED_JAVA_REPORT, MODIFIED_JAVA_FINGERPRINT_SOURCE_FILE, -1, true);

        assertThat(secondBuildResult.getNewIssues().size()).isEqualTo(1);
        assertThat(firstBuildResult.getIssues().get(0).getFingerprint())
                .isNotEqualTo(secondBuildResult.getIssues().get(0).getFingerprint());
    }

    @Test
    void shouldProduceSameFingerprints() {
        var project = createFreeStyleProject();

        var firstBuildResult = configureBuildForFingerprintTests(
                project, INITIAL_JAVA_REPORT, INITIAL_JAVA_FINGERPRINT_SOURCE_FILE, 2, false);

        var secondBuildResult = configureBuildForFingerprintTests(
                project, MODIFIED_JAVA_REPORT, MODIFIED_JAVA_FINGERPRINT_SOURCE_FILE, 2, true);

        assertThat(secondBuildResult.getNewIssues().size()).isEqualTo(0);
        assertThat(firstBuildResult.getIssues().get(0).getFingerprint())
                .isEqualTo(secondBuildResult.getIssues().get(0).getFingerprint());
    }

    private AnalysisResult configureBuildForFingerprintTests(
            final FreeStyleProject project,
            final String logFile,
            final String srcFile,
            final int linesLookAhead,
            final boolean warningEnabled) {
        copyFileToWorkspace(project, logFile, "log-java.txt");
        copyFileToWorkspace(project, srcFile, "FingerprintITest.java");

        var tool = createTool(new Java(), "**/*.txt");

        if (linesLookAhead != -1) {
            tool.setLinesLookAhead(linesLookAhead);
        }

        // else linesLookAhead defaults to 3

        if (!warningEnabled) {
            project.getPublishersList().add(new SimpleReferenceRecorder());
            enableWarnings(project, tool);
        }

        return scheduleBuildAndAssertStatus(project, Result.SUCCESS);
    }

    private AnalysisResult buildEclipseProject(final String... files) {
        var project = createFreeStyleProject();
        copyMultipleFilesToWorkspace(project, files);
        enableEclipseWarnings(project);

        return scheduleBuildAndAssertStatus(project, Result.SUCCESS);
    }

    private enum ColumnLink {
        SHOULD_HAVE_LINK,
        SHOULD_NOT_HAVE_LINK
    }
}
