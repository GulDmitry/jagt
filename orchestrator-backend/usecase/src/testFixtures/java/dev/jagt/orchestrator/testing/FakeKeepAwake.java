package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.KeepAwake;

public class FakeKeepAwake implements KeepAwake {

  private boolean held;

  public boolean held() {
    return held;
  }

  @Override
  public void hold() {
    held = true;
  }

  @Override
  public void release() {
    held = false;
  }
}
