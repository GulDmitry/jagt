package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.Sandbox;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.git.WorktreeHooks;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.service.worktree.LocalFiles;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WorktreeSetup {

  private final AgentRoles agent;
  private final OrchestratorPaths paths;
  private final ConfigService configService;
  private final FreshWorktree fresh;
  private final HostMachine host;

  /**
   * A step a ship instruction asks for, such as opening the request, is not left to a classifier's
   * guess.
   */
  // Spring injects it after construction, so it cannot be final
  @SuppressWarnings("PMD.ImmutableField")
  @Value("${orchestrator.agent-allowed-tools:}")
  private List<String> agentAllowedTools = List.of();

  /**
   * Every worktree written again for the set that now includes {@code added}, which the session may
   * edit.
   */
  public void attach(NewTask request, NewRepo added, List<NewRepo> repos) {
    repos.forEach(repo ->
        fill(
            request,
            repo,
            repos,
            repo.equals(added)
                ? agent.files().systemKnowledgeFile(repo.worktreePath())
                : agent.files().briefedFile(repo.worktreePath())));
    agent.provisioning().admit(repos.get(0).worktreePath(), added.worktreePath());
  }

  /** The project's own setup in a worktree jagt cut; it runs on its own, never inside a lock. */
  public void setUp(NewTask request, NewRepo repo) {
    fresh.setUp(request, repo);
  }

  /**
   * {@code repos} is every repository of the task, so the briefing can name the ones this agent may
   * edit.
   */
  public void fill(NewTask request, NewRepo repo, List<NewRepo> repos) {
    // Asked while the worktree holds nothing but the checkout: jagt's own links look the same
    // afterwards.
    fill(request, repo, repos, agent.files().systemKnowledgeFile(repo.worktreePath()));
  }

  private void fill(NewTask request, NewRepo repo, List<NewRepo> repos, Path systemKnowledge) {
    Path worktreePath = repo.worktreePath();
    WorktreeFiles.excludeOrchestratorPlumbing(repo.gitCommonDir(), agent.files());
    WorktreeHooks.install(worktreePath, request.taskId());
    fresh.nameStack(worktreePath);
    provision(
        worktreePath,
        WorktreeSandbox.of(
            configService.load().agent().sandboxOrDefault(), repos, host.home(), host.temp()));
    paths
        .deployWorktrees(repos, request.taskId())
        .forEach(deployWorktree -> agent.provisioning().admit(worktreePath, deployWorktree));
    WorktreeFiles.copyProjectFiles(repo.projectPath(), worktreePath, WorktreeFiles.PROJECT_FILES);
    LocalFiles.copyLocalFiles(localFolder(repo.config()), worktreePath, copyGlobs());
    FileIo.write(
        systemKnowledge,
        fresh
            .briefing()
            .of(
                request,
                repo,
                repos,
                configService.load().agent().autoplanOrDefault(),
                configService.load().agent().visualizeOrDefault(),
                configService.load().agent().diagnoseOrDefault(),
                configService.load().projects().keySet()));
    if (repo.primary()) {
      writeInstructions(worktreePath, request);
    }
  }

  /**
   * The base's gitignored files that {@code worktree.copyGlobs} names, copied into the worktree
   * again over what it holds, but for the files {@code tracked} names.
   */
  public LocalFiles.Refreshed refreshLocalFiles(
      ProjectConfig project, Path worktreePath, Set<String> tracked) {
    return LocalFiles.refreshLocalFiles(localFolder(project), worktreePath, copyGlobs(), tracked);
  }

  private static Path localFolder(ProjectConfig project) {
    return Path.of(project.localFilesOrPath());
  }

  private List<String> copyGlobs() {
    return configService.load().worktree().copyGlobsOrDefault();
  }

  /**
   * The folder a task with no repository plans in, briefed and provisioned as a worktree is,
   * without git.
   */
  public Path scratch(NewTask request) {
    Path folder = paths.scratch(request.taskId());
    try {
      Files.createDirectories(folder);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot create " + folder, e);
    }
    Path systemKnowledge = agent.files().systemKnowledgeFile(folder);
    provision(
        folder,
        WorktreeSandbox.scratch(
            configService.load().agent().sandboxOrDefault(), folder, host.home(), host.temp()));
    FileIo.write(
        systemKnowledge,
        fresh
            .briefing()
            .ofScratch(
                request,
                configService.load().agent().autoplanOrDefault(),
                configService.load().agent().visualizeOrDefault(),
                configService.load().agent().diagnoseOrDefault(),
                configService.load().projects().keySet()));
    writeInstructions(folder, request);
    return folder;
  }

  /** Which files exist and what is in them belongs to the runtime. */
  private void provision(Path worktreePath, Sandbox sandbox) {
    agent
        .provisioning()
        .provisionWorktree(
            AgentWorktree.of(worktreePath, paths.root())
                .withAllowedTools(agentAllowedTools)
                .withSandbox(sandbox));
  }

  /**
   * The instructions live where the session reads them, and a relay writes to that same one
   * worktree.
   */
  private static void writeInstructions(Path worktreePath, NewTask request) {
    if (request.instructions() != null && !request.instructions().isBlank()) {
      FileIo.write(worktreePath.resolve(Artifact.CONTEXT.fileName()), request.instructions());
      FileIo.write(worktreePath.resolve(Artifact.REQUEST.fileName()), request.instructions());
    }
  }
}
