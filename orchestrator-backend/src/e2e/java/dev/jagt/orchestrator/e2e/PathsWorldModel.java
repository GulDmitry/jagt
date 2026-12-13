package dev.jagt.orchestrator.e2e;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import java.nio.file.Path;
import org.springframework.context.ApplicationContext;

final class PathsWorldModel {

  private final ApplicationContext context;
  private final Path workspace;
  private final String task;

  PathsWorldModel(ApplicationContext context, Path workspace, String task) {
    this.context = context;
    this.workspace = workspace;
    this.task = task;
  }

  Path configFile() {
    return context.getBean(OrchestratorPaths.class).configFile();
  }

  Path webRepo() {
    return workspace.resolve("web");
  }

  Path webOrigin() {
    return workspace.resolve("web-origin.git");
  }

  Path webWorktree() {
    return workspace.resolve("root/tasks").resolve(task).resolve("worktrees/web");
  }

  String webRequest() {
    return RepositoryWorldModel.requestUrl(webOrigin());
  }

  String request() {
    return RepositoryWorldModel.requestUrl(origin());
  }

  Path origin() {
    return workspace.resolve("origin.git");
  }

  Path repo() {
    return workspace.resolve("proj");
  }

  Path worktree() {
    return workspace.resolve("root/tasks").resolve(task).resolve("worktrees/proj");
  }
}
