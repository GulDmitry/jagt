package dev.jagt.orchestrator.startup.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * The folder every checkout of one repository shares: where its branches and worktrees are
 * registered.
 */
final class GitCommonDir {

  private static final String GITDIR = "gitdir:";

  private GitCommonDir() {}

  static Optional<Path> of(Path checkout) throws IOException {
    Path dotGit = checkout.resolve(".git");
    if (Files.isDirectory(dotGit)) {
      return Optional.of(dotGit.toAbsolutePath().normalize());
    }
    if (!Files.isRegularFile(dotGit)) {
      return Optional.empty();
    }
    return linked(checkout, dotGit);
  }

  private static Optional<Path> linked(Path checkout, Path dotGit) throws IOException {
    String line = Files.readString(dotGit).strip();
    if (!line.startsWith(GITDIR)) {
      return Optional.empty();
    }
    Path gitDir = checkout.resolve(line.substring(GITDIR.length()).strip()).normalize();
    Path commonFile = gitDir.resolve("commondir");
    if (!Files.isRegularFile(commonFile)) {
      return Optional.of(gitDir.toAbsolutePath());
    }
    return Optional.of(
        gitDir.resolve(Files.readString(commonFile).strip()).toAbsolutePath().normalize());
  }
}
