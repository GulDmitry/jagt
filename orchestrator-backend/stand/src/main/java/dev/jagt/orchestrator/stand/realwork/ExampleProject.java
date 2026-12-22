package dev.jagt.orchestrator.stand.realwork;

import java.util.Arrays;
import java.util.Optional;

public enum ExampleProject {
  SHELF_API("shelf-api"),
  SHELF_CLIENT("shelf-client");

  private final String folder;

  ExampleProject(String folder) {
    this.folder = folder;
  }

  static Optional<ExampleProject> named(String folder) {
    return Arrays.stream(values()).filter(project -> project.folder.equals(folder)).findFirst();
  }

  public String folder() {
    return folder;
  }
}
