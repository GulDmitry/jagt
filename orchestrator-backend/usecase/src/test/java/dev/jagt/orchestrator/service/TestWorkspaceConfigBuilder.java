package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record TestWorkspaceConfigBuilder(Path root) {

  ConfigFile oneProject() {
    return ConfigFile.defaults()
        .withProjects(
            Map.of(
                "proj",
                new ProjectConfig(
                    root.resolve("repo").toString(), "origin/main", null, List.of())));
  }

  ConfigFile registryOn(String registryBase) {
    return ConfigFile.defaults()
        .withProjects(
            new LinkedHashMap<>(
                Map.of(
                    "api",
                    new ProjectConfig(
                        root.resolve("api-repo").toString(), "origin/main", null, List.of()),
                    "registry",
                    new ProjectConfig(
                        root.resolve("registry-repo").toString(), registryBase, null, List.of()))));
  }

  ConfigFile apiWeb() {
    return ConfigFile.defaults()
        .withProjects(
            new LinkedHashMap<>(
                Map.of(
                    "api",
                    new ProjectConfig(
                        root.resolve("api-repo").toString(), "origin/main", null, List.of()),
                    "web",
                    new ProjectConfig(
                        root.resolve("web-repo").toString(), "origin/release", null, List.of()))));
  }

  ConfigFile apiWebDev() {
    return ConfigFile.defaults()
        .withProjects(
            new LinkedHashMap<>(
                Map.of(
                    "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                    "web", new ProjectConfig("/web", "origin/main", "dev", List.of()))));
  }

  TaskState attaching() {
    return TaskStateBuilder.of(
            "api",
            root.resolve("data/tasks/ABC-7/worktrees/api").toString(),
            TaskStatus.IN_PROGRESS)
        .ticket(tb -> tb.alias("a1"))
        .work(wb -> wb.repoRequest("registry"))
        .build();
  }
}
