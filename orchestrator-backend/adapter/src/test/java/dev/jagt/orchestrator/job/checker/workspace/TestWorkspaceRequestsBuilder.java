package dev.jagt.orchestrator.job.checker.workspace;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.GitServicesModel;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record TestWorkspaceRequestsBuilder() {

  public static TestWorkspaceRequestsBuilder workspaceRequests() {
    return new TestWorkspaceRequestsBuilder();
  }

  public Path workspaceIn(Path repo) throws IOException {
    Path workspace = repo.resolve("workspace");
    Files.createDirectories(workspace.resolve("flows"));
    Files.writeString(workspace.resolve("flows/login.md"), "login flow");
    return workspace;
  }

  public ConfigFile projectsOf(Path repo) {
    return ConfigFile.defaults()
        .withProjects(
            Map.of("repo", new ProjectConfig(repo.toString(), "origin/main", null, List.of())));
  }

  public Answer<String> opened() {
    return new Answer<>(Optional.of("https://host.test/repo/-/merge_requests/7"), TokenUsage.NONE);
  }

  public Reading<String> openedRead() {
    return new Reading.Read<>("https://host.test/repo/-/merge_requests/7");
  }

  public WorkspaceRequests build(
      ConfigService config,
      OrchestratorPaths paths,
      Processes runner,
      CodeHost host,
      JobFaults faults) {
    return new WorkspaceRequests(
        config,
        paths.layout(),
        GitServicesModel.reads(GitServicesModel.commands(runner), runner),
        host,
        faults);
  }
}
