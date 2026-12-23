package dev.jagt.orchestrator.adapter.flows;

import dev.jagt.orchestrator.config.role.RoleOptions.Flows;
import java.time.Duration;
import java.util.List;
import lombok.With;

@With
public record TestFlowsBuilder(
    String driver,
    String path,
    List<String> command,
    Duration timeout,
    List<String> setup,
    List<String> lock) {

  public static TestFlowsBuilder flows() {
    return new TestFlowsBuilder(
        "playwright", "/flows", List.of("npx"), Duration.ofMinutes(2), List.of(), List.of());
  }

  public static TestFlowsBuilder setupFlows() {
    return flows().withSetup(List.of("npm", "ci")).withLock(List.of("package-lock.json"));
  }

  public Flows build() {
    return new Flows(driver, path, command, timeout, setup, lock);
  }
}
