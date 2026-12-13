package dev.jagt.orchestrator.service;

import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.util.List;

public record SessionHostModel(
    TaskWindows tasks,
    WindowScreen screen,
    WindowInput input,
    AgentRuntime runtime,
    AgentRoles roles,
    WorktreeDiffs changes) {

  public static SessionHostModel claude() {
    TaskWindows tasks = mock(TaskWindows.class);
    when(tasks.sessionName(null)).thenReturn("jagt");
    AgentRuntime runtime = mock(AgentRuntime.class);
    when(runtime.models()).thenReturn(List.of("opus", "sonnet"));
    when(runtime.displayName()).thenReturn("Claude");
    return new SessionHostModel(
        tasks,
        mock(WindowScreen.class),
        mock(WindowInput.class),
        runtime,
        mock(AgentRoles.class, RETURNS_DEEP_STUBS),
        mock(WorktreeDiffs.class));
  }

  public void agentRunning(String session, String taskId) {
    when(screen.taskWindowState(session, taskId))
        .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
  }
}
