package io.jenkins.plugins.analysis.core.util;

import com.google.errorprone.annotations.MustBeClosed;
import edu.hm.hafner.analysis.Issue;
import edu.hm.hafner.analysis.Report;
import edu.hm.hafner.util.FilteredLog;
import hudson.FilePath;
import hudson.model.Run;
import io.jenkins.plugins.prism.CollectOptions;
import io.jenkins.plugins.prism.SourceCodeRetention;
import io.jenkins.plugins.prism.SourceFile;
import io.jenkins.plugins.prism.SourceStore;
import java.io.FileNotFoundException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Set;
import java.util.zip.ZipFile;
import org.apache.commons.io.FilenameUtils;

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
        return SourceStore.of(run).find(getStoreName(issue)).isPresent()
                || canAccess(getFile(run, issue.getFileName()))
                || canAccess(getZipFile(run, issue.getFileName()));
    }

    /**
     * Returns the name that is used to collect and find the affected file of an issue in the {@link SourceStore}: the
     * absolute path that has been resolved in the workspace or in the source directories during the post-processing.
     * So files with the same name in different source directories are not mixed up. If the path could not be
     * resolved, then the file name of the issue is returned.
     *
     * @param issue
     *         the issue
     *
     * @return the name of the affected file in the store
     */
    static String getStoreName(final Issue issue) {
        return issue.getAbsolutePath();
    }

    /**
     * Returns whether the issue is part of the specified file of the {@link SourceStore}. The file might have been stored
     * by another plugin: then the file name of the issue is compared with the path of the file.
     *
     * @param run
     *         the run that contains the issue and the file
     * @param issue
     *         the issue
     * @param file
     *         the file in the {@link SourceStore} of the run
     *
     * @return {@code true} if the issue is part of the file, {@code false} otherwise
     */
    public static boolean isAffectedFile(final Run<?, ?> run, final Issue issue, final SourceFile file) {
        var name = getStoreName(issue);
        var isCandidate = file.getAliases().contains(name)
                || file.getPath().equals(name)
                || file.getPath().equals(issue.getFileName());
        return isCandidate
                && SourceStore.of(run)
                        .find(name)
                        .map(SourceFile::getPath)
                        .orElse(issue.getFileName())
                        .equals(file.getPath());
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
     * @param issue
     *         the issue in the file to read
     * @param sourceEncoding
     *         the encoding of the files of older builds
     *
     * @return the reader
     * @throws IOException
     *         if the file could not be found
     */
    @MustBeClosed
    static Reader openReader(final Run<?, ?> build, final Issue issue, final Charset sourceEncoding)
            throws IOException {
        var store = SourceStore.of(build);
        var sourceFile = store.find(getStoreName(issue));
        if (sourceFile.isPresent()) {
            return store.openReader(sourceFile.get());
        }
        return new InputStreamReader(asStream(build, issue.getFileName()), sourceEncoding);
    }

    private static InputStream asStream(final Run<?, ?> build, final String fileName) throws IOException {
        var file = getFile(build, fileName);
        if (canAccess(file)) {
            return Files.newInputStream(file);
        }
        return extractFromZip(build, fileName);
    }

    private static InputStream extractFromZip(final Run<?, ?> build, final String fileName) throws IOException {
        return openZipEntry(getZipFile(build, fileName), FilenameUtils.getName(fileName));
    }

    // The returned stream owns the ZIP file and closes it when the caller closes the stream.
    @SuppressWarnings({"PMD.UseTryWithResources", "PMD.ExceptionAsFlowControl"})
    static InputStream openZipEntry(final Path path, final String entryName) throws IOException {
        var zip = openArchive(path);
        boolean transferred = false;
        try {
            var entry = zip.getEntry(entryName);
            if (entry == null) {
                throw new IOException("Missing source entry in " + path + ": " + entryName);
            }
            var stream = new FilterInputStream(zip.getInputStream(entry)) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        zip.close();
                    }
                }
            };
            transferred = true;
            return stream;
        } finally {
            if (!transferred) {
                zip.close();
            }
        }
    }

    private static ZipFile openArchive(final Path path) throws IOException {
        try {
            return new ZipFile(path.toFile());
        } catch (NoSuchFileException exception) {
            var missing = new FileNotFoundException(path.toString());
            missing.initCause(exception);
            throw missing;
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
        var fileNames = report.stream()
                .filter(issue -> !ConsoleLogHandler.isInConsoleLog(issue.getFileName()))
                .map(AffectedFilesResolver::getStoreName)
                .distinct()
                .toList();
        var options = new CollectOptions.Builder(CONSUMER, report.getId())
                .withSourceCodeEncoding(sourceCodeEncoding)
                .withSourceDirectories(sourceDirectories)
                .withRetention(sourceCodeRetention)
                .withLegacyFolder(AFFECTED_FILES_FOLDER_NAME) // the folder of older builds
                .build();
        SourceStore.of(run).collect(run, workspace, fileNames, options, log);

        report.mergeLogMessages(log);
    }
}
