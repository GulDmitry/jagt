package dev.jagt.orchestrator.port.terminal;

import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;

/** What a task's window on a session host shows. */
public interface WindowScreen {
  /**
   * What is happening in the task's window: {@code Gone} when no window holds the task, {@code
   * Unreadable} when the session cannot list its windows.
   */
  Reading<WindowState> taskWindowState(String session, String taskId);

  /**
   * What the task's window shows, its styling kept: {@code Gone} when no window holds the task,
   * {@code Unreadable} when it is there but cannot be read.
   */
  Reading<String> screenOf(String session, String taskId);

  /**
   * The last lines an agent printed before it exited, while its window still shows them: {@code
   * Gone} while it runs or once the window is gone, {@code Unreadable} when the window cannot be
   * read.
   */
  Reading<String> exitTail(String session, String taskId);

  /**
   * When the window last showed any activity, as epoch millis: {@code Gone} when no window holds
   * the task, {@code Unreadable} when the window cannot be read.
   */
  Reading<Long> lastWindowActivityMillis(String session, String taskId);

  /**
   * The command the agent started at or after {@code sinceMillis} that still runs, a tool in
   * flight: {@code Gone} while none, and where {@code sinceMillis} is 0, as the agent's own helpers
   * cannot then be told from it; {@code Unreadable} when the window cannot be read.
   */
  Reading<Session.Command> agentCommand(String session, String taskId, long sinceMillis);

  /** What is happening in a task's window right now. */
  enum WindowState {
    /** The window is there but the agent is gone; what is left is the shell it ran in. */
    DEAD_SHELL,
    /** The agent is running. */
    AGENT_RUNNING
  }
}
