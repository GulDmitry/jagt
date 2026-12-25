package dev.jagt.orchestrator.guard.tree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

/** Whether git tracks a path, asked of the repository the working directory is in. */
public final class GitTracked implements Predicate<String> {

  private final Path directory;

  public GitTracked(Path directory) {
    this.directory = directory;
  }

  @Override
  public boolean test(String path) {
    if (path.isEmpty() || path.startsWith("-") || path.startsWith("/dev/")) {
      return false;
    }
    if (Files.isDirectory(directory.resolve(path))) {
      return false;
    }
    ProcessBuilder git =
        new ProcessBuilder(
                "git",
                "--literal-pathspecs",
                "-C",
                directory.toString(),
                "ls-files",
                "--error-unmatch",
                "--",
                path)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD);
    try {
      return git.start().waitFor() == 0;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot ask git about " + path, e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted asking git about " + path, e);
    }
  }
}
