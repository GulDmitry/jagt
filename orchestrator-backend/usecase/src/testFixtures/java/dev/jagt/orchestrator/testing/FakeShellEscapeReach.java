package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.reach.ShellEscapeReach;

public final class FakeShellEscapeReach implements ShellEscapeReach {

  private final boolean ready;

  private FakeShellEscapeReach(boolean ready) {
    this.ready = ready;
  }

  public static FakeShellEscapeReach open() {
    return new FakeShellEscapeReach(true);
  }

  public static FakeShellEscapeReach closed() {
    return new FakeShellEscapeReach(false);
  }

  @Override
  public boolean ready() {
    return ready;
  }
}
