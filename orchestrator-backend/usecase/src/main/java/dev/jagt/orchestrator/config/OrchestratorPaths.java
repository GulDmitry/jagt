package dev.jagt.orchestrator.config;

import dev.jagt.orchestrator.config.home.InstalledJar;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.port.host.layout.ScratchPaths;
import dev.jagt.orchestrator.port.host.layout.TaskPaths;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/**
 * Resolves the orchestrator root: the install home of a jar run from {@code versions/<v>/}, else by
 * walking up from the launch directory to a committed marker. TWO are accepted, so the root does
 * not depend on whether the stdio bridge file is still there.
 */
@Component
public class OrchestratorPaths {

  private static final java.util.List<String> ROOT_MARKERS =
      java.util.List.of("jagt.desktop.yml.dist", "mcp_client.js");

  private final Path root;
  private final Path configFile;
  private final Layout layout;
  private final TaskPaths taskPaths;
  private final ScratchPaths scratchPaths;
  private final RecordPaths recordPaths;
  private final CodeReviewPaths codeReviewPaths;
  private final MarkerPaths markerPaths;
  private final OlderPlacements olderPlacements;
  private final Path homeData;

  public OrchestratorPaths(OrchestratorProperties properties, HostMachine host) {
    root =
        properties.root() != null && !properties.root().isBlank()
            ? Path.of(properties.root()).toAbsolutePath().normalize()
            : findRoot(host);
    homeData = underHome(host.home());
    configFile = resolve(properties.configFile(), "jagt.yml");
    Path data =
        properties.data() != null && !properties.data().isBlank()
            ? Path.of(properties.data()).toAbsolutePath().normalize()
            : root.resolve("data");
    layout =
        new Layout(
            data,
            properties.stateFile() != null && !properties.stateFile().isBlank()
                ? Path.of(properties.stateFile()).toAbsolutePath().normalize()
                : null);
    taskPaths = new TaskPaths(layout);
    scratchPaths = new ScratchPaths(layout, taskPaths);
    recordPaths = new RecordPaths(layout);
    codeReviewPaths = new CodeReviewPaths(layout, recordPaths);
    markerPaths = new MarkerPaths(layout);
    olderPlacements = new OlderPlacements(layout, markerPaths, recordPaths, taskPaths);
  }

  /** Where a task's checkout of one project is cut. */
  public Path worktree(String projectKey, String taskId) {
    return taskPaths.worktree(TaskName.slug(taskId), projectKey);
  }

  /** Where a task's deploy worktree stands in one project. */
  public Path deployWorktree(String projectKey, String taskId) {
    return taskPaths.deployWorktree(TaskName.slug(taskId), projectKey);
  }

  /** Every deploy worktree a task of these repositories can stand in, each once. */
  public List<Path> deployWorktrees(List<NewRepo> repos, String taskId) {
    return repos.stream()
        .filter(
            repo -> repo.config().deployBranch() != null && !repo.config().deployBranch().isBlank())
        .map(repo -> deployWorktree(repo.project(), taskId))
        .distinct()
        .toList();
  }

  /** Separate from the deploy worktree, which may be sitting in a conflict. */
  public Path revertWorktree(String projectKey, String taskId) {
    return taskPaths.revertWorktree(TaskName.slug(taskId), projectKey);
  }

  /** Where the data folder lies by default, outside any checkout. */
  public Path homeData() {
    return homeData;
  }

  @Bean
  public Layout layout() {
    return layout;
  }

  @Bean
  public TaskPaths taskPaths() {
    return taskPaths;
  }

  @Bean
  public ScratchPaths scratchPaths() {
    return scratchPaths;
  }

  @Bean
  public RecordPaths recordPaths() {
    return recordPaths;
  }

  @Bean
  public CodeReviewPaths codeReviewPaths() {
    return codeReviewPaths;
  }

  @Bean
  public MarkerPaths markerPaths() {
    return markerPaths;
  }

  @Bean
  public OlderPlacements olderPlacements() {
    return olderPlacements;
  }

  public Path root() {
    return root;
  }

  public Path configFile() {
    return configFile;
  }

  /** Everything of one task: its worktrees, plan baseline, ticket text and scratch. */
  public Path task(String taskId) {
    return taskPaths.task(TaskName.slug(taskId));
  }

  /** The last approved plan of a task. */
  public Path planBaseline(String taskId) {
    return taskPaths.planBaseline(TaskName.slug(taskId));
  }

  /** A task's ticket text as first read. */
  public Path ticketText(String taskId) {
    return taskPaths.ticketText(TaskName.slug(taskId));
  }

  /** The folder a task with no repository plans in. */
  public Path scratch(String taskId) {
    return scratchPaths.scratch(TaskName.slug(taskId));
  }

  public boolean isScratchOf(Path folder, String taskId) {
    return scratchPaths.isScratchOf(folder, TaskName.slug(taskId));
  }

  private Path resolve(@Nullable String override, String defaultName) {
    return override != null && !override.isBlank()
        ? Path.of(override).toAbsolutePath().normalize()
        : root.resolve(defaultName);
  }

  /**
   * Answered WITHOUT a Spring context: a launch has to hand Spring that file before there is one.
   */
  public static Path configFileOutside(String[] args, HostMachine host) {
    String named = named(args, "--orchestrator.config-file=");
    String env = System.getenv("ORCHESTRATOR_CONFIG_FILE");
    String override = named != null ? named : env;
    if (override != null && !override.isBlank()) {
      return Path.of(override).toAbsolutePath().normalize();
    }
    return rootOutside(args, host).resolve("jagt.yml");
  }

  private static @Nullable String named(String[] args, String flag) {
    for (String arg : args) {
      if (arg.startsWith(flag)) {
        return arg.substring(flag.length());
      }
    }
    return null;
  }

  /** Answered WITHOUT a Spring context, as {@link #configFileOutside}. */
  public static Path dataOutside(String[] args, HostMachine host) {
    return defaultData(rootOutside(args, host), host.home());
  }

  private static Path underHome(Path home) {
    return home.resolve(".jagt").resolve("data").toAbsolutePath().normalize();
  }

  /** An existing {@code <root>/data} with a state stays in use; else the home's. */
  private static Path defaultData(Path root, Path home) {
    Path inRoot = root.resolve("data");
    return Files.exists(inRoot.resolve("jagt").resolve("state.json")) ? inRoot : underHome(home);
  }

  /** The install home, where the jar's own files are placed; empty when the root is named. */
  public static Optional<Path> installedRootOutside(String[] args, HostMachine host) {
    return installedRoot(
        args,
        host.env("ORCHESTRATOR_ROOT").orElse(null),
        host.jar().map(Path::toString).orElse(""));
  }

  public static Optional<Path> installedRoot(
      String[] args, @Nullable String env, String classPath) {
    String named = named(args, "--orchestrator.root=");
    boolean chosen = (named != null && !named.isBlank()) || (env != null && !env.isBlank());
    return chosen ? Optional.empty() : InstalledJar.onClassPath(classPath).map(InstalledJar::root);
  }

  private static Path rootOutside(String[] args, HostMachine host) {
    String named = named(args, "--orchestrator.root=");
    String env = host.env("ORCHESTRATOR_ROOT").orElse(null);
    String root = named != null ? named : env;
    return root != null && !root.isBlank()
        ? Path.of(root).toAbsolutePath().normalize()
        : findRoot(host);
  }

  private static Path findRoot(HostMachine host) {
    String env = host.env("ORCHESTRATOR_ROOT").orElse(null);
    if (env != null && !env.isBlank()) {
      return Path.of(env).toAbsolutePath().normalize();
    }
    Optional<InstalledJar> installed = host.jar().flatMap(InstalledJar::at);
    if (installed.isPresent()) {
      return installed.get().root();
    }
    Path start = host.workingDir().toAbsolutePath().normalize();
    for (Path dir = start; dir != null; dir = dir.getParent()) {
      for (String marker : ROOT_MARKERS) {
        if (Files.exists(dir.resolve(marker))) {
          return dir;
        }
      }
    }
    throw new IllegalStateException(
        "Cannot locate orchestrator root: none of "
            + ROOT_MARKERS
            + " found in "
            + start
            + " or any parent. Set ORCHESTRATOR_ROOT.");
  }
}
