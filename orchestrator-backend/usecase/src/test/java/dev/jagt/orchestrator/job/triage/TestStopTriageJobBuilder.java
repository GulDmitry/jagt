package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.service.repo.TestRequestLabellingBuilder.requestLabelling;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.session.RoleConfig;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.StopLog;
import dev.jagt.orchestrator.service.stop.StopAnnouncements;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.service.stop.StopPolicy;
import java.time.Clock;
import java.util.Map;
import lombok.With;
import tools.jackson.databind.json.JsonMapper;

@With
public record TestStopTriageJobBuilder(Arbiter.Profile masterProfile, boolean triage) {

  public static TestStopTriageJobBuilder stopTriageJob() {
    return new TestStopTriageJobBuilder(Arbiter.Profile.OFF, true);
  }

  public ConfigFile config() {
    return ConfigFile.defaults().withRoles(Map.of("triage", new RoleConfig(triage, null)));
  }

  public StopTriageJob build(
      ConfigService configService,
      StopTriagePanel panel,
      StateService state,
      OrchestratorPaths paths,
      Clock clock) {
    return new StopTriageJob(
        configService,
        _ -> masterProfile,
        panel,
        new StopLifts(
            new StopPolicy(
                _ -> masterProfile,
                ConfigFile.defaults()::loopBreakerOrDefault,
                new StopAnnouncements(
                    new StopLog(new JsonMapper(), paths.recordPaths()),
                    requestLabelling().build())),
            state,
            clock));
  }
}
