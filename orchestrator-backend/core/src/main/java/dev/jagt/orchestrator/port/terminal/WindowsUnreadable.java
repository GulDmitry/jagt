package dev.jagt.orchestrator.port.terminal;

import dev.jagt.orchestrator.port.PortFailure;

/**
 * The session's windows could not be listed, which says nothing about whether one exists; the cause
 * is in the message.
 */
public class WindowsUnreadable extends PortFailure {

  private static final long serialVersionUID = 1L;

  public WindowsUnreadable(String message) {
    super(message);
  }

  public WindowsUnreadable(String message, Throwable cause) {
    super(message, cause);
  }
}
