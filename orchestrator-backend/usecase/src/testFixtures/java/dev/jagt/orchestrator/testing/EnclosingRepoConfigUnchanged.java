package dev.jagt.orchestrator.testing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * A suite that changes the git config of the repository around its working directory fails and
 * leaves that config as it found it: the config is shared by every worktree of the repository.
 */
public final class EnclosingRepoConfigUnchanged implements LauncherSessionListener {

  private final Path start;
  private Optional<Path> config = Optional.empty();
  private String before = "";

  public EnclosingRepoConfigUnchanged() {
    this(Path.of("").toAbsolutePath());
  }

  public EnclosingRepoConfigUnchanged(Path start) {
    this.start = start;
  }

  @Override
  public void launcherSessionOpened(LauncherSession session) {
    config = sharedConfigAbove(start);
    before = config.map(EnclosingRepoConfigUnchanged::read).orElse("");
  }

  @Override
  public void launcherSessionClosed(LauncherSession session) {
    config.ifPresent(file -> {
      if (!read(file).equals(before)) {
        write(file, before);
        throw new IllegalStateException("a test changed the git config of " + file);
      }
    });
  }

  private static Optional<Path> sharedConfigAbove(Path from) {
    for (Path directory = from; directory != null; directory = directory.getParent()) {
      Path dotGit = directory.resolve(".git");
      if (Files.isDirectory(dotGit)) {
        return Optional.of(dotGit.resolve("config"));
      }
      if (Files.isRegularFile(dotGit)) {
        return Optional.of(commonDirectoryOf(directory, read(dotGit)).resolve("config"));
      }
    }
    return Optional.empty();
  }

  private static Path commonDirectoryOf(Path worktree, String dotGitFile) {
    Path gitDirectory = worktree.resolve(dotGitFile.replaceFirst("^gitdir:\\s*", "").strip());
    Path commonFile = gitDirectory.resolve("commondir");
    return Files.isRegularFile(commonFile)
        ? gitDirectory.resolve(read(commonFile).strip()).normalize()
        : gitDirectory;
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  private static void write(Path file, String content) {
    try {
      Files.writeString(file, content);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot restore " + file, e);
    }
  }
}
