package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.task.launch.TaskName;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Component;

/** The orchestrator root, its config file and the folders of a task's checkouts. */
@Component
public class OrchestratorPaths implements TaskFolders {

  private final Path root;
  private final Path configFile;
  private final PathComponents components;
  private final Path homeData;
  private final Path liveData;
  private final Instance instance;

  public OrchestratorPaths(OrchestratorProperties properties, HostMachine host) {
    root = OrchestratorRoot.chosen(properties.root(), () -> OrchestratorRoot.findRoot(host));
    homeData = OrchestratorRoot.underHome(host.home());
    liveData = OrchestratorRoot.liveData(root, host.home());
    instance = Instance.of(properties.instance());
    configFile = OrchestratorRoot.chosen(properties.configFile(), () -> root.resolve("jagt.yml"));
    Path data = OrchestratorRoot.chosen(properties.data(), () -> root.resolve("data"));
    components =
        PathComponents.over(
            new Layout(
                data,
                properties.stateFile() != null && !properties.stateFile().isBlank()
                    ? Path.of(properties.stateFile()).toAbsolutePath().normalize()
                    : null));
  }

  @Override
  public PathComponents components() {
    return components;
  }

  /** Where a task's checkout of one project is cut. */
  public Path worktree(String projectKey, String taskId) {
    return taskPaths().worktree(TaskName.slug(taskId), projectKey);
  }

  /** Where a task's deploy worktree stands in one project. */
  public Path deployWorktree(String projectKey, String taskId) {
    return taskPaths().deployWorktree(TaskName.slug(taskId), projectKey);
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
    return taskPaths().revertWorktree(TaskName.slug(taskId), projectKey);
  }

  /** Where the data folder lies by default, outside any checkout. */
  public Path homeData() {
    return homeData;
  }

  public Instance instance() {
    return instance;
  }

  /** Where the live instance writes by default: the folder a copy must never share. */
  public Path liveData() {
    return liveData;
  }

  public Path root() {
    return root;
  }

  public Path configFile() {
    return configFile;
  }
}
