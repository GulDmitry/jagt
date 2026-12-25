package dev.jagt.orchestrator.guard.tree;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

/**
 * Whether a write lands in the tracked tree: onto a file git tracks, or a new file in a folder
 * below the repository's root that holds tracked files, git-ignored paths and paths outside the
 * repository excepted.
 */
public final class TrackedTarget implements Predicate<String> {

  private final Path directory;
  private final GitTracked git;

  public TrackedTarget(Path directory, GitTracked git) {
    this.directory = directory;
    this.git = git;
  }

  @Override
  public boolean test(String path) {
    if (path.isEmpty() || path.startsWith("-") || path.startsWith("/dev/")) {
      return false;
    }
    Path target = directory.resolve(path).normalize();
    if (Files.isDirectory(target)) {
      return false;
    }
    return git.tracks(spelled(path)) || isNewInTrackedFolder(target);
  }

  private static String spelled(String path) {
    return Path.of(path).isAbsolute() ? path : Path.of(path).normalize().toString();
  }

  private boolean isNewInTrackedFolder(Path target) {
    Path folder = target.getParent();
    while (folder != null && !Files.isDirectory(folder)) {
      folder = folder.getParent();
    }
    if (folder == null) {
      return false;
    }
    boolean belowRoot = git.prefix(folder).filter(prefix -> !prefix.isEmpty()).isPresent();
    return belowRoot
        && !git.ignores(folder, folder.relativize(target).toString())
        && git.holdsTracked(folder);
  }
}
