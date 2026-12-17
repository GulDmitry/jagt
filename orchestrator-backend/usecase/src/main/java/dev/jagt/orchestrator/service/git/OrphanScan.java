package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.LocalFiles;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** The worktree directories no task owns, found beside the repository and under the data folder. */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrphanScan {

  private final ConfigService configService;
  private final StateService stateService;
  private final OrchestratorPaths paths;

  public List<Orphan> scan() {
    Map<Path, Orphan> found = new LinkedHashMap<>();
    Set<String> owned = ownedDirectoryNames();
    ConfigFile config = configService.load();
    List<PathMatcher> secretMatchers =
        LocalFiles.localFileMatchers(config.worktree().copyGlobsOrDefault());
    config
        .projects()
        .forEach((projectKey, project) -> {
          Path projectPath = Path.of(project.path()).toAbsolutePath().normalize();
          besideRepository(projectKey, projectPath, owned, secretMatchers, found);
          underData(projectKey, secretMatchers, found);
          underLegacyWorktrees(projectKey, owned, secretMatchers, found);
        });
    return List.copyOf(found.values());
  }

  private void besideRepository(
      String projectKey,
      Path projectPath,
      Set<String> owned,
      List<PathMatcher> secretMatchers,
      Map<Path, Orphan> found) {
    Path parent = projectPath.getParent();
    if (parent == null || !Files.isDirectory(parent)) {
      return;
    }
    for (String name :
        orphanNames(
            directoryNames(parent),
            projectKey,
            owned,
            name -> checkoutIn(parent.resolve(name)) != Checkout.ABSENT)) {
      Path path = parent.resolve(name);
      if (!path.equals(projectPath) && !somebodyElses(name, path)) {
        found.putIfAbsent(path, orphan(name, path, projectKey, secretMatchers));
      }
    }
  }

  private Orphan orphan(
      String name, Path path, String projectKey, List<PathMatcher> secretMatchers) {
    return new Orphan(name, path, projectKey, SecretFiles.count(path, secretMatchers));
  }

  private void underData(
      String projectKey, List<PathMatcher> secretMatchers, Map<Path, Orphan> found) {
    if (!Files.isDirectory(paths.layout().tasks())) {
      return;
    }
    Set<String> live = new java.util.HashSet<>();
    Set<Path> recorded = new java.util.HashSet<>();
    stateService
        .tasks()
        .forEach((taskId, task) -> {
          live.add(TaskName.slug(taskId));
          task.repos().stream()
              .map(TaskRepo::worktreePath)
              .filter(path -> path != null && !path.isBlank())
              .forEach(path -> recorded.add(Path.of(path).toAbsolutePath().normalize()));
        });
    for (String slug : directoryNames(paths.layout().tasks())) {
      Path worktree = paths.worktree(projectKey, slug);
      List<Path> candidates =
          List.of(
              worktree,
              paths.deployWorktree(projectKey, slug),
              paths.revertWorktree(projectKey, slug));
      for (Path path : candidates) {
        boolean owned = live.contains(slug) && (!path.equals(worktree) || recorded.contains(path));
        if (Files.isDirectory(path) && !owned) {
          found.putIfAbsent(
              path, orphan(slug + "/" + path.getFileName(), path, projectKey, secretMatchers));
        }
      }
    }
  }

  private void underLegacyWorktrees(
      String projectKey,
      Set<String> owned,
      List<PathMatcher> secretMatchers,
      Map<Path, Orphan> found) {
    Path own = paths.taskPaths().legacyWorktrees(projectKey);
    if (!Files.isDirectory(own)) {
      return;
    }
    directoryNames(own).stream()
        .filter(name -> !owned.contains(name))
        .forEach(name -> {
          Path path = own.resolve(name);
          found.putIfAbsent(path, orphan(name, path, projectKey, secretMatchers));
        });
  }

  /**
   * A checkout under a name jagt could have cut but carrying no file of jagt's: a worktree somebody
   * made by hand, whose work is nobody's business here. Only the task's own name is ambiguous — a
   * {@code -deploy} or {@code -revert} one nothing but jagt ever writes.
   */
  private static boolean somebodyElses(String name, Path path) {
    return !name.endsWith("-deploy")
        && !name.endsWith("-revert")
        && checkoutIn(path) == Checkout.PRESENT
        && WorktreeFiles.OWN_FILES.stream().noneMatch(file -> Files.exists(path.resolve(file)));
  }

  /**
   * A {@code -deploy} or {@code -revert} suffix is a round nobody finished, and a leftover just the
   * same.
   */
  static Set<String> orphanNames(
      List<String> directoryNames,
      String projectKey,
      Set<String> ownedNames,
      java.util.function.Predicate<String> mayHoldCheckout) {
    return directoryNames.stream()
        .filter(name ->
            name.endsWith("-" + projectKey) || name.endsWith("-deploy") || name.endsWith("-revert"))
        .filter(name ->
            !ownedNames.contains(name) || (name.endsWith("-deploy") && !mayHoldCheckout.test(name)))
        .collect(java.util.stream.Collectors.toCollection(TreeSet::new));
  }

  /**
   * A linked worktree's {@code .git} is a POINTER and outlives the registration it names, so a
   * removal that unregistered and then failed to delete leaves one behind, checkout and copied
   * secrets and all. A pointer that cannot be read is neither present nor absent.
   */
  private static Checkout checkoutIn(Path directory) {
    Path marker = directory.resolve(".git");
    if (Files.isDirectory(marker)) {
      return Checkout.PRESENT;
    }
    try {
      String pointer = Files.readString(marker).strip();
      return pointer.startsWith("gitdir:")
              && Files.exists(directory.resolve(pointer.substring("gitdir:".length()).strip()))
          ? Checkout.PRESENT
          : Checkout.ABSENT;
    } catch (NoSuchFileException _) {
      return Checkout.ABSENT;
    } catch (IOException e) {
      log.atWarn()
          .setMessage("checkout pointer unreadable")
          .addKeyValue("path", marker)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the folder is not counted an orphan")
          .log();
      return Checkout.UNREADABLE;
    }
  }

  /**
   * Directory names a live task owns: EVERY repository's worktree, plus the deploy and revert
   * worktrees a conflict may have left.
   */
  private Set<String> ownedDirectoryNames() {
    Set<String> owned = new java.util.HashSet<>();
    stateService
        .tasks()
        .forEach((taskId, task) -> {
          owned.add(TaskName.slug(taskId) + "-deploy");
          owned.add(TaskName.slug(taskId) + "-revert");
          task.repos().stream()
              .map(TaskRepo::worktreePath)
              .filter(path -> path != null && !path.isBlank())
              .map(path -> Path.of(path).getFileName())
              .filter(java.util.Objects::nonNull)
              .forEach(name -> owned.add(name.toString()));
        });
    return owned;
  }

  private static List<String> directoryNames(Path parent) {
    try (Stream<Path> entries = Files.list(parent)) {
      List<String> names = new ArrayList<>();
      entries.filter(Files::isDirectory).forEach(dir -> names.add(dir.getFileName().toString()));
      return names;
    } catch (IOException e) {
      log.atWarn()
          .setMessage("worktree scan failed")
          .addKeyValue("path", parent)
          .addKeyValue("cause", e.toString())
          .log();
      return List.of();
    }
  }
}
