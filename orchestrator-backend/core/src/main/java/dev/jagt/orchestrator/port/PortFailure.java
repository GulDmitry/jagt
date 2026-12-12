package dev.jagt.orchestrator.port;

import org.jspecify.annotations.Nullable;

/** A port's driver could not reach what lies outside jagt; never a programming error. */
public class PortFailure extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  public PortFailure(String message) {
    super(message);
  }

  public PortFailure(String message, @Nullable Throwable cause) {
    super(message, cause);
  }
}
