package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.BranchStrategy;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.text.Blank;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;

/**
 * What belongs to the AGENT rather than to jagt stays behind {@link AgentRuntime}: this class never
 * learns what a given agent's config file is called.
 */
@Service
@RequiredArgsConstructor
public class TaskProvisioning {

  private final ConfigService configService;
  private final StateService stateService;
  private final NewTaskWorktrees worktrees;
  private final InstructedStarts starts;
  private final Clock clock;

  /** The git remote a project's branches are shared through. */
  public Remote remoteOf(String projectKey) {
    return configService.project(projectKey).gitRemote();
  }

  public String initializeTask(NewTask requested) {
    if (requested.projectKeys().isEmpty()) {
      return initializeUnplaced(requested);
    }
    ConfigFile config = configService.load();
    NewTask request = TaskOpening.withMarkedBase(requested, config);
    String taskId = request.taskId();
    LaunchMode launch = AgentSessions.launchMode(request.mode());
    BranchStrategy strategy = BranchStrategy.of(request.branchStrategy());
    List<NewRepo> repos;
    String alias;
    // The cap and the duplicate checks in cut() read what putTask writes.
    synchronized (this) {
      repos = worktrees.cut(request, config, strategy);
      alias = nextAlias(taskId);
      boolean registered = false;
      try {
        // Only the OVERRIDE is persisted: a task that took the project default must keep following
        // it.
        register(
            request,
            config,
            repos.stream().map(NewRepo::registered).toList(),
            alias,
            request.baseBranch() == null || request.baseBranch().isBlank()
                ? null
                : repos.get(0).baseBranch(),
            worktrees.trust(repos));
        registered = true;
      } finally {
        if (!registered) {
          worktrees.uncut(request, repos, strategy);
        }
      }
    }
    boolean setUp = false;
    try {
      worktrees.setUp(request, repos);
      setUp = true;
    } finally {
      if (!setUp) {
        stateService.removeTask(taskId);
        worktrees.uncut(request, repos, strategy);
      }
    }
    NewRepo session = repos.get(0);
    return started(
        taskId,
        alias,
        session.worktreePath(),
        launch,
        "worktree created at " + session.worktreePath(),
        taskId
            + " is "
            + alias
            + " — agent running on "
            + taskId
            + (strategy == BranchStrategy.RESUME ? " (resumed)" : " from " + session.baseBranch())
            + alsoIn(repos)
            + ".");
  }

  private String initializeUnplaced(NewTask request) {
    String taskId = request.taskId();
    ConfigFile config = configService.load();
    LaunchMode launch = AgentSessions.launchMode(request.mode());
    Path folder;
    String alias;
    synchronized (this) {
      folder = worktrees.scratch(request, config);
      alias = nextAlias(taskId);
      boolean registered = false;
      try {
        register(
            request,
            config,
            List.of(TaskRepo.of(null, folder.toString())),
            alias,
            request.baseBranch() == null || request.baseBranch().isBlank()
                ? null
                : request.baseBranch(),
            null);
        registered = true;
      } finally {
        if (!registered) {
          FileIo.deleteTree(folder);
        }
      }
    }
    return started(
        taskId,
        alias,
        folder,
        launch,
        "scratch folder created at " + folder,
        taskId + " is " + alias + " — agent planning in " + folder + ", no project yet.");
  }

  private void register(
      NewTask request,
      ConfigFile config,
      List<TaskRepo> repos,
      String alias,
      @Nullable String baseBranch,
      @Nullable GitTrust trust) {
    TaskState born =
        TaskStateBuilder.of(null, null, TaskStatus.NEW)
            .repos(repos)
            .standing(standing -> standing.lastActiveAt(clock.millis()))
            .ticket(ticket ->
                ticket
                    .alias(alias)
                    .title(request.title())
                    .ticketUrl(Blank.toNull(request.ticketUrl()))
                    .trackerType(Blank.toNull(request.trackerType()))
                    .baseBranch(baseBranch)
                    .openedBy(OriginContext.current()))
            .round(round -> round.autoReview(config.autoReview().enabledOrDefault()))
            .gate(gate -> gate.gitTrust(trust))
            .build();
    TaskReducer reducer = stateService.reducer();
    String opening = Blank.toNull(request.instructions());
    TaskState instructed =
        opening == null
            ? born
            : reducer
                .books()
                .instructions()
                .added(born, opening, Placement.STANDING, clock.millis());
    stateService.putTask(
        request.taskId(),
        reducer
            .gates()
            .planAsked(
                plansFirst(request, config, born)
                    ? reducer.gates().autoplanned(instructed)
                    : instructed,
                AgentSessions.launchMode(request.mode()) == LaunchMode.PLAN));
  }

  private String started(
      String taskId, String alias, Path folder, LaunchMode launch, String created, String result) {
    try {
      starts.start(taskId, alias, folder, launch);
    } catch (IllegalStateException
        | IllegalArgumentException
        | UncheckedIOException
        | JacksonException e) {
      return "Task "
          + taskId
          + " registered and "
          + created
          + ", but the agent session failed to start: "
          + e.getMessage()
          + " Fix the cause and call open_task_tab(\""
          + taskId
          + "\") — do NOT call initialize_task again.";
    }
    return result
        + (launch == LaunchMode.PLAN
            ? " Plan mode: read plan.md, then approve-plan " + alias + "."
            : "");
  }

  private static boolean plansFirst(NewTask request, ConfigFile config, TaskState born) {
    String key = request.projectKey();
    ProjectConfig project = key == null ? null : config.projects().get(key);
    boolean designApproved = project != null && project.approvesDesignOf(request.labels());
    return !designApproved
        && (config.agent().autoplanOrDefault().enabledOrDefault() || born.ticket().openedOutside());
  }

  private static String alsoIn(List<NewRepo> repos) {
    return repos.size() < 2
        ? ""
        : ", also in "
            + repos.stream().skip(1).map(NewRepo::project).collect(Collectors.joining(", "));
  }

  private String nextAlias(String taskId) {
    String letter = taskId.substring(0, 1).toLowerCase(Locale.ROOT);
    var used =
        stateService.tasks().values().stream()
            .map(taskState -> taskState.ticket().alias())
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    for (int i = 1; ; i++) {
      String candidate = letter + i;
      if (!used.contains(candidate)) {
        return candidate;
      }
    }
  }
}
