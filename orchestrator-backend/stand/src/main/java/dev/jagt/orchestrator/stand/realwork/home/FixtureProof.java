package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runs each project's own pipeline, retry, deploy and peer commands once in a home and fails naming
 * the first that answers wrong. {@code port} is the one the deployed service listens on.
 */
record FixtureProof(StandShell.Runner shell, Path root, int port) {

  private static final String PIPELINE = "./ci.sh";
  private static final String DEPLOY = "./deploy.sh";
  private static final String GREEN = "success";

  List<String> answers(List<ExampleProject> projects) throws IOException {
    List<String> answers = new ArrayList<>();
    try {
      for (ExampleProject project : projects) {
        answers.addAll(proved(project));
      }
    } finally {
      if (projects.contains(ExampleProject.SHELF_API)) {
        shell.run(
            new HomePaths(root).checkout(ExampleProject.SHELF_API),
            List.of(DEPLOY, "stop"),
            environment(ExampleProject.SHELF_API));
      }
    }
    return List.copyOf(answers);
  }

  private List<String> proved(ExampleProject project) throws IOException {
    HomePaths paths = new HomePaths(root);
    String head = said(project, List.of("git", "rev-parse", "HEAD"));
    String state = said(project, List.of(PIPELINE, "state", head));
    if (!GREEN.equals(state)) {
      throw new StandFailure(project.folder() + ": the seed's pipeline is " + state);
    }
    said(project, List.of(PIPELINE, "retry", head));
    if (Files.exists(paths.pipelines(project).resolve(head + ".state"))) {
      throw new StandFailure(project.folder() + ": retry kept the pipeline's state of " + head);
    }
    String deployed = said(project, List.of(DEPLOY));
    String title = Files.readAllLines(paths.checkout(project).resolve("README.md")).getFirst();
    said(project, List.of("./peer.sh", "README.md", title, title + " and its peer"));
    String base =
        said(
            project,
            List.of("git", "--git-dir", paths.remote(project).toString(), "rev-parse", "main"));
    if (base.equals(head)) {
      throw new StandFailure(project.folder() + ": the peer's commit did not reach the base");
    }
    return List.of(
        project.folder() + " pipeline of the seed: " + state,
        project.folder() + " retry: the state is forgotten",
        project.folder() + " deploy: " + deployed,
        project.folder() + " peer: the base moved to " + base);
  }

  private String said(ExampleProject project, List<String> command) {
    StandShell.Result result =
        shell.run(new HomePaths(root).checkout(project), command, environment(project));
    if (result.exit() != 0) {
      throw new StandFailure(
          project.folder()
              + ": "
              + String.join(" ", command)
              + " exited "
              + result.exit()
              + ": "
              + result.output().strip());
    }
    return result.output().strip();
  }

  private Map<String, String> environment(ExampleProject project) {
    HomePaths paths = new HomePaths(root);
    return Map.of(
        "CI_STORE", paths.pipelines(project).toString(),
        "DEPLOY_ROOT", paths.deployed().toString(),
        "SHELF_PORT", Integer.toString(port),
        "SHELF_API", "http://127.0.0.1:" + port,
        "SHELF_API_DIR", paths.checkout(ExampleProject.SHELF_API).toString());
  }
}
