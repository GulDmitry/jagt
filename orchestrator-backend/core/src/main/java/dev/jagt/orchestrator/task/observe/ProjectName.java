package dev.jagt.orchestrator.task.observe;

public record ProjectName(String value) {

  public ProjectName {
    if (value.isBlank()) {
      throw new IllegalArgumentException("project name is blank");
    }
  }
}
