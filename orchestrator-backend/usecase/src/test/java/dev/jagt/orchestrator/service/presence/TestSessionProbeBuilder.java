package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.session.SessionRoles;

public record TestSessionProbeBuilder() {

  public static TestSessionProbeBuilder sessionProbe() {
    return new TestSessionProbeBuilder();
  }

  public SessionProbe build(
      ConfigService config, SessionScreens sessions, DowntimeRecord downtimes) {
    return build(config, sessions, sessionRoles().build(), downtimes);
  }

  public SessionProbe build(
      ConfigService config, SessionScreens sessions, SessionRoles roles, DowntimeRecord downtimes) {
    return new SessionProbe(config, sessions, roles, downtimes);
  }
}
