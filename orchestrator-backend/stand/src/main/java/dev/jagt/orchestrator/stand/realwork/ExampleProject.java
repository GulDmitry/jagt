package dev.jagt.orchestrator.stand.realwork;

import java.util.Arrays;
import java.util.Optional;

public enum ExampleProject {
  SHELF_API("shelf-api", "./scripts/reset-db.sh"),
  SHELF_CLIENT("shelf-client", "");

  private final String folder;
  private final String setup;

  ExampleProject(String folder, String setup) {
    this.folder = folder;
    this.setup = setup;
  }

  /** The command a fresh checkout needs run once, blank where it needs none. */
  public String setup() {
    return setup;
  }

  static Optional<ExampleProject> named(String folder) {
    return Arrays.stream(values()).filter(project -> project.folder.equals(folder)).findFirst();
  }

  public String folder() {
    return folder;
  }
}
