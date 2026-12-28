package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.session.TestSessionVerdictBuilder.sessionVerdict;

import dev.jagt.orchestrator.job.idlesession.SessionEndings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import java.nio.file.Path;
import java.time.Clock;
import lombok.With;

@With
public record TestWatchdogServiceBuilder(Path root) {

  public static TestWatchdogServiceBuilder watchdogService() {
    return new TestWatchdogServiceBuilder(Path.of("/state"));
  }

  public WatchdogService build(
      StateService state, SessionProbe probe, Clock clock, SessionEndings endings) {
    return new WatchdogService(
        state, sessionVerdict().withRoot(root).build(state, probe), clock, endings);
  }
}
