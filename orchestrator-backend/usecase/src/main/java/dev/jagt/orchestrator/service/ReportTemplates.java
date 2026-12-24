package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;

/** The sections a task's hand-back carries. */
public final class ReportTemplates {

  private ReportTemplates() {}

  /** The template of the first project listed, the task's primary one; empty where none. */
  public static List<String> of(ConfigFile config, List<String> projectsOnTask) {
    return projectsOnTask.stream()
        .findFirst()
        .map(config.projects()::get)
        .map(ProjectConfig::reportTemplate)
        .orElse(List.of());
  }
}
