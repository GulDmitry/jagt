package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;

import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import lombok.With;

@With
public record TestTaskProvisioningBuilder(Path root) {

  public static TestTaskProvisioningBuilder taskProvisioning() {
    return new TestTaskProvisioningBuilder(Path.of("/state"));
  }

  public Wired build(ConfigService config, NewTaskWorktrees worktrees, InstructedStarts sessions) {
    StateService state = stateService().withRoot(root).build();
    return new Wired(
        new TaskProvisioning(config, state, worktrees, sessions, new FakeClock()), state);
  }

  public record Wired(TaskProvisioning provisioning, StateService state) {}
}
