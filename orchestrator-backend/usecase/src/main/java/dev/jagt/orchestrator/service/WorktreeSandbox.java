package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.service.ConfigFile.SandboxConfig;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

final class WorktreeSandbox {

  private static final Path TEMP = Path.of("/tmp");

  /** A remote spoken to over ssh, which no web proxy carries. */
  static final List<String> EXCLUDED =
      List.of("git push *", "git fetch *", "git pull *", "git clone *", "git ls-remote *", "ssh *");

  private static final String GITDIR = "gitdir:";

  private WorktreeSandbox() {}

  static Sandbox of(
      SandboxConfig config, List<NewRepo> repos, Path home, Path tempDir, List<Path> toolState) {
    Set<Path> writable = new LinkedHashSet<>();
    repos.forEach(repo -> {
      writable.add(real(repo.worktreePath()));
      writable.add(real(repo.gitCommonDir()));
    });
    return of(config, writable, home, tempDir, toolState);
  }

  private static Sandbox of(
      SandboxConfig config, Set<Path> writable, Path home, Path tempDir, List<Path> toolState) {
    if (!config.enabledOrDefault()) {
      return Sandbox.off();
    }
    // A JVM opens its attach socket here, not in /tmp: denied, a test that mocks with an agent
    // cannot start.
    writable.add(real(tempDir));
    writable.add(real(TEMP));
    Stream.concat(toolState.stream(), config.allowWritePaths(home).stream())
        .map(WorktreeSandbox::real)
        .forEach(writable::add);
    return Sandbox.on(
            List.copyOf(writable),
            Stream.concat(EXCLUDED.stream(), config.excludedCommandsOrEmpty().stream())
                .distinct()
                .toList())
        .withNetwork(
            config.allowedDomainsOrEvery(),
            config.outsideAllowedOrDefault(),
            config.weakNetworkOrDefault());
  }

  static Sandbox scratch(
      SandboxConfig config, Path folder, Path home, Path tempDir, List<Path> toolState) {
    return of(config, new LinkedHashSet<>(Set.of(real(folder))), home, tempDir, toolState);
  }

  /** Worktrees already cut: each itself and the git directory it shares, which a commit writes. */
  static Sandbox cut(
      SandboxConfig config, List<Path> worktrees, Path home, Path tempDir, List<Path> toolState) {
    Set<Path> writable = new LinkedHashSet<>();
    for (Path worktree : worktrees) {
      writable.add(real(worktree));
      sharedGitDirectory(worktree).ifPresent(writable::add);
    }
    return of(config, writable, home, tempDir, toolState);
  }

  private static Optional<Path> sharedGitDirectory(Path worktree) {
    return FileIo.read(worktree.resolve(".git"))
        .map(String::strip)
        .filter(pointer -> pointer.startsWith(GITDIR))
        .map(pointer -> Path.of(pointer.substring(GITDIR.length()).strip()))
        .map(Path::getParent)
        .map(Path::getParent)
        .map(WorktreeSandbox::real);
  }

  /** A sandbox matches the path a write resolves to, so a symlinked {@code /tmp} allows nothing. */
  static Path real(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException _) {
      return path.toAbsolutePath().normalize();
    }
  }
}
