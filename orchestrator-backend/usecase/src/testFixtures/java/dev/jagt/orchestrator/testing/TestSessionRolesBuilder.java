package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;

/** The roles of a running CLI that does nothing, unless a test replaces one, and its drivers. */
public record TestSessionRolesBuilder(AgentRoles running, List<CliDriver> drivers) {

  public static TestSessionRolesBuilder sessionRoles() {
    return new TestSessionRolesBuilder(
        new AgentRoles(
            (_, _) -> "run",
            _ -> {},
            worktree -> worktree.resolve("AGENTS.md"),
            new AgentScreen() {},
            _ -> new Reading.Gone<>()),
        List.of());
  }

  public TestSessionRolesBuilder withRunning(AgentRoles roles) {
    return new TestSessionRolesBuilder(roles, drivers);
  }

  public TestSessionRolesBuilder withTranscript(AgentTranscript transcript) {
    return new TestSessionRolesBuilder(
        new AgentRoles(
            running.launch(),
            running.provisioning(),
            running.files(),
            running.screen(),
            transcript),
        drivers);
  }

  public TestSessionRolesBuilder withLaunch(AgentLaunch launch) {
    return new TestSessionRolesBuilder(
        new AgentRoles(
            launch,
            running.provisioning(),
            running.files(),
            running.screen(),
            running.transcript()),
        drivers);
  }

  public TestSessionRolesBuilder withProvisioning(AgentProvisioning provisioning) {
    return new TestSessionRolesBuilder(
        new AgentRoles(
            running.launch(),
            provisioning,
            running.files(),
            running.screen(),
            running.transcript()),
        drivers);
  }

  public TestSessionRolesBuilder withFiles(AgentFiles files) {
    return new TestSessionRolesBuilder(
        new AgentRoles(
            running.launch(),
            running.provisioning(),
            files,
            running.screen(),
            running.transcript()),
        drivers);
  }

  public TestSessionRolesBuilder withDrivers(List<CliDriver> changed) {
    return new TestSessionRolesBuilder(running, changed);
  }

  public SessionRoles build() {
    return new SessionRoles(running, new CliDrivers(drivers));
  }
}
