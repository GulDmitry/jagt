package dev.jagt.orchestrator.port.terminal;

/** Input typed into a task's window on a session host. */
public interface WindowInput {
  /**
   * Types a line into the session as if a human had, without touching focus; false when it is gone.
   */
  boolean nudgeTaskWindow(String session, String taskId, String message);

  /** Presses Enter in the task's window, sending what its input holds; false when it is gone. */
  boolean submitTaskWindow(String session, String taskId);

  /** Presses one key in the task's window; false when it is gone. */
  boolean pressTaskWindow(String session, String taskId, Key key);

  /** The keys a human can press in a task's window; text goes through {@link #nudgeTaskWindow}. */
  enum Key {
    ESCAPE,
    UP,
    DOWN,
    LEFT,
    RIGHT,
    TAB,
    SPACE,
    ENTER,
    CTRL_C,
    CTRL_U,
    DIGIT_1,
    DIGIT_2,
    DIGIT_3,
    DIGIT_4,
    DIGIT_5,
    DIGIT_6,
    DIGIT_7,
    DIGIT_8,
    DIGIT_9
  }
}
