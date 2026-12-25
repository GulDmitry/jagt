package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.service.FakeWorktreeContainers;
import lombok.With;

@With
public record TestStackOrderBuilder() {

  public static TestStackOrderBuilder stackOrder() {
    return new TestStackOrderBuilder();
  }

  public StackOrder build() {
    return new StackOrder(new FakeWorktreeContainers());
  }
}
