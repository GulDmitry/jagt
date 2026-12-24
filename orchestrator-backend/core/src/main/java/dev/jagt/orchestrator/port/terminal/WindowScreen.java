package dev.jagt.orchestrator.port.terminal;

import dev.jagt.orchestrator.task.session.Session;
import java.util.Optional;

/** What a task's window on a session host shows. */
public interface WindowScreen {
  /**
   * A session that cannot list its windows throws: unknown is never {@link WindowState#MISSING}.
   */
  WindowState taskWindowState(String session, String taskId);

  /**
   * What the task's window shows, its styling kept; empty when it is gone, a throw when it is there
   * but unread. A failed read throws as every adapter read does; the three answers are a value,
   * empty and the throw.
   */
  Optional<String> screenOf(String session, String taskId);

  /**
   * The last lines an agent printed before it exited, while its window still shows them; empty
   * while it runs or once the window is gone. A failed read throws.
   */
  Optional<String> exitTail(String session, String taskId);

  /**
   * When the window last showed any activity, as epoch millis — 0 when there is none; a throw when
   * unreadable.
   */
  long lastWindowActivityMillis(String session, String taskId);

  /**
   * The command the agent started at or after {@code sinceMillis} that still runs, a tool in
   * flight; empty while none, and where {@code sinceMillis} is 0, as the agent's own helpers cannot
   * then be told from it. A failed read throws.
   */
  Optional<Session.Command> agentCommand(String session, String taskId, long sinceMillis);

  /** What is happening in a task's window right now. */
  enum WindowState {
    /** No window by that name — nothing was ever started, or it closed itself. */
    MISSING,
    /** The window is there but the agent is gone; what is left is the shell it ran in. */
    DEAD_SHELL,
    /** The agent is running. */
    AGENT_RUNNING
  }
}
