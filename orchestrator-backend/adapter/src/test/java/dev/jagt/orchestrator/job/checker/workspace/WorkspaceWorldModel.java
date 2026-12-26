package dev.jagt.orchestrator.job.checker.workspace;

import static dev.jagt.orchestrator.job.checker.workspace.TestWorkspacePathsBuilder.workspacePaths;
import static dev.jagt.orchestrator.job.checker.workspace.TestWorkspaceRequestsBuilder.workspaceRequests;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.GitRepos;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.io.IOException;
import java.nio.file.Path;

public final class WorkspaceWorldModel {

  public static final String BRANCH = "jagt/acceptance-acceptance";

  private final Processes runner = new ProcessRunner();
  private final ConfigService config = mock(ConfigService.class);
  private final CodeHost host = mock(CodeHost.class);
  private final FakeJobFaults faults = new FakeJobFaults();
  private final WorkspaceRequests requests;
  private final Path repo;
  private final Path workspace;

  public WorkspaceWorldModel(Path dir) throws IOException {
    repo = GitRepos.clone(runner, dir, "repo", "base");
    workspace = workspaceRequests().workspaceIn(repo);
    when(config.load()).thenReturn(workspaceRequests().projectsOf(repo));
    requests = workspaceRequests().build(config, workspacePaths().build(dir), runner, host, faults);
    when(host.openRequest(eq("repo"), any(), any())).thenReturn(workspaceRequests().opened());
    when(host.openRequestOf(eq("repo"), any(), eq(BRANCH)))
        .thenReturn(workspaceRequests().openedRead());
  }

  public Processes runner() {
    return runner;
  }

  public ConfigService config() {
    return config;
  }

  public CodeHost host() {
    return host;
  }

  public FakeJobFaults faults() {
    return faults;
  }

  public void propose(Path folder, String taskId) {
    requests.propose("acceptance", folder, taskId);
  }

  public void propose(String taskId) {
    propose(workspace, taskId);
  }

  public String branchFiles() {
    return git("ls-tree", "-r", "--name-only", "origin/" + BRANCH).stdout();
  }

  public Processes.Result git(String... args) {
    return GitRepos.git(runner, repo, args);
  }

  public Path repo() {
    return repo;
  }

  public Path workspace() {
    return workspace;
  }
}
