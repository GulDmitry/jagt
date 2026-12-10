package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Which agent runs here is never assumed: window titles, liveness and the words in these messages
 * all come from the runtime.
 */
@Service
@RequiredArgsConstructor
public class AgentSessions {

  private static final String PLAN_MODE = "plan";

  private final StateService stateService;
  private final TaskWindows taskWindows;
  private final AgentRuntime runtime;
  private final AgentRoles roles;
  private final FlowRules rules;
  private final AgentWindows windows;

  public void startAgent(
      String taskId, @Nullable String alias, Path worktreePath, LaunchMode mode) {
    windows.openTab(taskId, alias, worktreePath, mode, null);
  }

  /**
   * What provisioning wrote outside the worktree is the runtime's to undo, and only it knows what
   * that was.
   */
  public void forgetWorktree(Path worktreePath) {
    roles.provisioning().retireWorktree(worktreePath);
  }

  public void killWindows(String taskId) {
    taskWindows.killTaskWindows(windows.session(taskId), taskId);
  }

  public Optional<String> viewerToClose() {
    return windows.viewerToClose();
  }

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  public String openTaskTab(String rawTaskId, @Nullable String mode) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    TaskState task = requireTask(taskId);
    LaunchMode launch = launchMode(mode);
    if (launch == LaunchMode.PLAN && !rules.planMayComeFirst(task.standing().status())) {
      throw Refusal.byState(
          "Task "
              + taskId
              + " is "
              + task.standing().status()
              + ", so it cannot open in plan mode: a plan is what comes before the code, not after"
              + " it");
    }
    stateService.reduce(
        taskId, (reducer, was) -> reducer.gates().planAsked(was, launch == LaunchMode.PLAN));
    String session =
        windows.openTab(
            taskId, task.ticket().alias(), Path.of(task.placement().worktreePath()), launch, null);
    return "New "
        + runtime.displayName()
        + " session started for "
        + taskId
        + " in tab '"
        + taskId
        + "' of session '"
        + session
        + "' (worktree "
        + task.placement().worktreePath()
        + ")"
        + (launch == LaunchMode.PLAN
            ? "; it plans first, and the plan is approved on the board with approve-plan"
            : "");
  }

  /** The worktree and the state entry stay. */
  public String closeTaskTab(String rawTaskId) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    TaskState task = requireTask(taskId);
    int killed = taskWindows.killTaskWindows(windows.session(taskId), taskId);
    return killed == 0
        ? "No tab named '" + taskId + "' found — the session was already closed."
        : "Closed "
            + killed
            + " tab(s) for "
            + taskId
            + "; the "
            + runtime.displayName()
            + " session is terminated. Worktree kept: "
            + task.placement().worktreePath();
  }

  /** A session that is gone or dead is re-entered first: focus must always land on a live agent. */
  public Focused focusTask(String rawTaskId) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    TaskState task = requireTask(taskId);
    String session = windows.session(taskId);
    String dedicatedTitle = windows.viewerTitle();
    boolean revived;
    try {
      revived = !windows.running(session, taskId);
      if (revived) {
        taskWindows.reviveTaskWindow(
            session,
            dedicatedTitle,
            taskId,
            task.ticket().alias(),
            Path.of(task.placement().worktreePath()));
      }
      taskWindows.focusTaskWindow(session, dedicatedTitle, taskId);
    } catch (WindowsUnreadable unread) {
      throw Refusal.byState("Nothing was focused: " + unread.getMessage(), unread);
    }
    return new Focused(taskId, dedicatedTitle, revived ? runtime.displayName() : null);
  }

  public AgentProvisioning.Admission admit(String taskId, Path directory) {
    return roles
        .provisioning()
        .admit(
            Path.of(requireTask(stateService.canonicalTaskId(taskId)).placement().worktreePath()),
            directory);
  }

  /**
   * `plan` = the agent plans first and the plan is approved on the board; `auto` = straight to
   * work.
   */
  static LaunchMode launchMode(@Nullable String mode) {
    if (mode == null || "auto".equalsIgnoreCase(mode)) {
      return LaunchMode.WORK;
    }
    if (PLAN_MODE.equalsIgnoreCase(mode)) {
      return LaunchMode.PLAN;
    }
    throw new IllegalArgumentException("Unknown mode '" + mode + "'. Allowed: auto, plan");
  }

  /**
   * {@code revivedAs} names the agent re-entered because the session was down; null where it ran.
   */
  public record Focused(String taskId, String viewerTitle, @Nullable String revivedAs) {}
}
