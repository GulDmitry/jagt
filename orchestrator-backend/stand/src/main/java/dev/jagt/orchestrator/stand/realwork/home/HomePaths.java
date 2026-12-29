package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import java.nio.file.Path;

/** Where each piece of a run's home lies under its root. */
public record HomePaths(Path root) {

  Path seed(ExampleProject project) {
    return root.resolve("seed").resolve(project.folder());
  }

  public Path remote(ExampleProject project) {
    return root.resolve("remotes").resolve(project.folder() + ".git");
  }

  public Path checkout(ExampleProject project) {
    return root.resolve("checkouts").resolve(project.folder());
  }

  public Path pipelines(ExampleProject project) {
    return root.resolve("ci").resolve(project.folder());
  }

  public Path deployed() {
    return root.resolve("deployed");
  }

  Path tickets() {
    return root.resolve("TICKETS.md");
  }

  Path passwordHash() {
    return root.resolve("password-hash");
  }

  Path heard() {
    return root.resolve("heard.log");
  }

  Path bin() {
    return root.resolve("bin");
  }

  Path session() {
    return root.resolve("dry-session.sh");
  }
}
