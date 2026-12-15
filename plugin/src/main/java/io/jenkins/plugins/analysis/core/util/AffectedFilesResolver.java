package io.jenkins.plugins.analysis.core.util;

import com.google.errorprone.annotations.MustBeClosed;
import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.util.FilteredLog;
import hudson.FilePath;
import hudson.model.Run;
import io.jenkins.plugins.prism.CollectOptions;
import io.jenkins.plugins.prism.SourceCodeRetention;
import io.jenkins.plugins.prism.SourceStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.Strings;

/**
 * Copies all affected files that are referenced in at least one of the issues to the {@link SourceStore} of the build.
 * These files can be inspected in the UI later on. Older builds contain the affected files in the folder
 * {@value #AFFECTED_FILES_FOLDER_NAME} of the build: these files are still supported for reading.
 *
 * @author Ullrich Hafner
 */
public class AffectedFilesResolver {
    /** The name of the plugin in the consumers of the {@link SourceStore}. */
    static final String CONSUMER = "warnings";

    /** Folder with the affected files within Jenkins' build results of older builds. */
    public static final String AFFECTED_FILES_FOLDER_NAME = "files-with-issues";

    private static final String ZIP_EXTENSION = ".zip";
    private static final String TEXT_EXTENSION = ".tmp";

    /**
     * Returns whether the affected file in Jenkins' build folder does exist and is readable.
     *
     * @param run
     *         the run referencing the build folder
     * @param issue
     *         the issue in the affected file
     *
     * @return the file
     */
    public static boolean hasAffectedFile(final Run<?, ?> run, final Issue issue) {
        return SourceStore.of(run).find(issue.getFileName()).isPresent()
                || canAccess(getFile(run, issue.getFileName()))
                || canAccess(getZipFile(run, issue.getFileName()));
    }

    private static boolean canAccess(final Path file) {
        return Files.isReadable(file);
    }

    /**
     * Opens a reader for the affected file. The file is read from the {@link SourceStore} of the build (these files are
     * encoded in UTF-8). In older builds, the file is read from the folder of affected files using the specified
     * encoding.
     *
     * @param build
     *         the build
     * @param fileName
     *         the file name of the file to read
     * @param sourceEncoding
     *         the encoding of the files of older builds
     *
     * @return the reader
     * @throws IOException
     *         if the file could not be found
     */
    @MustBeClosed
    static Reader openReader(final Run<?, ?> build, final String fileName, final Charset sourceEncoding)
            throws IOException {
        var store = SourceStore.of(build);
        var sourceFile = store.find(fileName);
        if (sourceFile.isPresent()) {
            return store.openReader(sourceFile.get());
        }
        return new InputStreamReader(asStream(build, fileName), sourceEncoding);
    }

    private static InputStream asStream(final Run<?, ?> build, final String fileName) throws IOException {
        try {
            var file = getFile(build, fileName);
            if (canAccess(file)) {
                return Files.newInputStream(file);
            }

            return extractFromZip(build, fileName);
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    private static InputStream extractFromZip(final Run<?, ?> build, final String fileName)
            throws IOException, InterruptedException {
        Path tempDir = Files.createTempDirectory(AFFECTED_FILES_FOLDER_NAME);
        var unzippedSourcesDir = new FilePath(tempDir.toFile());
        try {
            var zipFile = getZipFile(build, fileName);
            var inputZipFile = new FilePath(zipFile.toFile());
            inputZipFile.unzip(unzippedSourcesDir);
            Strings.CS.removeEnd(zipFile.toString(), ZIP_EXTENSION);
            var sourceFile = tempDir.resolve(FilenameUtils.getName(fileName));

            return Files.newInputStream(sourceFile);
        } finally {
            try {
                unzippedSourcesDir.deleteRecursive();
            } catch (IOException | InterruptedException ignored) {
                // ignore
            }
        }
    }

    /**
     * Returns the affected file in Jenkins' build folder.
     *
     * @param run
     *         the run referencing the build folder
     * @param fileName
     *         the file name in the folder of affected files
     *
     * @return the file
     */
    public static Path getFile(final Run<?, ?> run, final String fileName) {
        return getPath(run, getTempName(fileName)); // Warnings plugin < 11.0.0
    }

    /**
     * Returns the affected file in Jenkins' build folder.
     *
     * @param run
     *         the run referencing the build folder
     * @param fileName
     *         the file name in the folder of affected files
     *
     * @return the file
     */
    public static Path getZipFile(final Run<?, ?> run, final String fileName) {
        return getPath(run, getZipName(fileName));
    }

    private static Path getPath(final Run<?, ?> run, final String zipName) {
        return run.getRootDir().toPath().resolve(AFFECTED_FILES_FOLDER_NAME).resolve(zipName);
    }

    /**
     * Returns a file name for a temporary file that will hold the contents of the source.
     *
     * @param fileName
     *         the file name to convert
     *
     * @return the temporary name
     */
    private static String getTempName(final String fileName) {
        return Integer.toHexString(fileName.hashCode()) + TEXT_EXTENSION;
    }

    private static String getZipName(final String fileName) {
        return getTempName(fileName) + ZIP_EXTENSION;
    }

    /**
     * Copies all files with issues from the workspace to the {@link SourceStore} of the build. Afterward, the
     * affected files of previous builds are deleted, if required by the retention strategy.
     *
     * @param run
     *         the run to store the files for
     * @param report
     *         the issues
     * @param workspace
     *         the workspace on the agent
     * @param sourceDirectories
     *         additional source directories to resolve relative file names
     * @param sourceCodeEncoding
     *         the encoding of the source code files
     * @param sourceCodeRetention
     *         the retention strategy of the source code files
     *
     * @throws InterruptedException
     *         if the user cancels the processing
     */
    public void storeAffectedFiles(
            final Run<?, ?> run,
            final Report report,
            final FilePath workspace,
            final Set<String> sourceDirectories,
            final Charset sourceCodeEncoding,
            final SourceCodeRetention sourceCodeRetention)
            throws InterruptedException {
        var log = new FilteredLog("Errors while storing the affected files:");
        var fileNames = report.getFiles().stream()
                .filter(fileName -> !ConsoleLogHandler.isInConsoleLog(fileName))
                .toList();
        var options = new CollectOptions.Builder(CONSUMER, report.getId())
                .withSourceCodeEncoding(sourceCodeEncoding)
                .withSourceDirectories(sourceDirectories)
                .withRetention(sourceCodeRetention)
                .build();
        SourceStore.of(run).collect(run, workspace, fileNames, options, log);

        // the files of older builds are stored in a folder of the warnings plugin
        sourceCodeRetention.cleanup(run, AFFECTED_FILES_FOLDER_NAME, log);

        report.mergeLogMessages(log);
    }
}
