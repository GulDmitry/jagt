package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.SessionLog;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;

/** A driver of one CLI whose every role does nothing, unless a test replaces it. */
public record TestCliDriverBuilder(
    AgentRuntime identity,
    AgentLaunch launch,
    AgentProvisioning provisioning,
    AgentFiles files,
    AgentScreen screen,
    AgentTranscript transcript,
    SessionLog log,
    Optional<SubscriptionUsage> usage) {

  public static TestCliDriverBuilder cliDriver(String cli) {
    return new TestCliDriverBuilder(
        new NamedRuntime(cli),
        (_, _) -> cli,
        _ -> {},
        worktree -> worktree.resolve("AGENTS.md"),
        new AgentScreen() {},
        _ -> new Reading.Gone<>(),
        (_, from, _) -> SessionLog.Spent.nothing(from),
        Optional.empty());
  }

  public TestCliDriverBuilder withIdentity(AgentRuntime changed) {
    return new TestCliDriverBuilder(
        changed, launch, provisioning, files, screen, transcript, log, usage);
  }

  public TestCliDriverBuilder withLaunch(AgentLaunch changed) {
    return new TestCliDriverBuilder(
        identity, changed, provisioning, files, screen, transcript, log, usage);
  }

  public TestCliDriverBuilder withProvisioning(AgentProvisioning changed) {
    return new TestCliDriverBuilder(
        identity, launch, changed, files, screen, transcript, log, usage);
  }

  public TestCliDriverBuilder withScreen(AgentScreen changed) {
    return new TestCliDriverBuilder(
        identity, launch, provisioning, files, changed, transcript, log, usage);
  }

  public TestCliDriverBuilder withTranscript(AgentTranscript changed) {
    return new TestCliDriverBuilder(
        identity, launch, provisioning, files, screen, changed, log, usage);
  }

  public TestCliDriverBuilder withLog(SessionLog changed) {
    return new TestCliDriverBuilder(
        identity, launch, provisioning, files, screen, transcript, changed, usage);
  }

  public TestCliDriverBuilder withUsage(Optional<SubscriptionUsage> changed) {
    return new TestCliDriverBuilder(
        identity, launch, provisioning, files, screen, transcript, log, changed);
  }

  public CliDriver build() {
    return new CliDriver(
        identity,
        launch,
        provisioning,
        files,
        screen,
        transcript,
        new AgentWords() {},
        new CliDriver.Spend(log, usage));
  }

  private record NamedRuntime(String cli) implements AgentRuntime {

    @Override
    public String displayName() {
      return cli;
    }
  }
}
