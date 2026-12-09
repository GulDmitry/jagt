package dev.jagt.orchestrator.job.session;

import static dev.jagt.orchestrator.job.session.TestSilenceAlertBuilder.silenceAlert;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import java.nio.file.Path;
import lombok.With;

@With
public record TestSessionVerdictBuilder(Path root) {

  public static TestSessionVerdictBuilder sessionVerdict() {
    return new TestSessionVerdictBuilder(Path.of("/state"));
  }

  public OrchestratorProperties properties() {
    return OrchestratorProperties.defaults()
        .withRoot(root.toString())
        .withData(root.toString())
        .withStateFile(root.resolve("state.json").toString());
  }

  public SessionVerdict build(StateService state, SessionProbe probe) {
    return new SessionVerdict(state, properties(), probe, silenceAlert().build(state));
  }
}
