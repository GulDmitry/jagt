package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.config.session.RoleConfig;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.role.RoleSettings;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import lombok.With;

@With
public record TestCheckerCheckJobBuilder(Path roleFile) {

  public static TestCheckerCheckJobBuilder checkerCheckJob() {
    return new TestCheckerCheckJobBuilder(Path.of("../../roles/acceptance/role.yml.dist"));
  }

  public ConfigFile config() {
    return ConfigFile.defaults().withRoles(Map.of("acceptance", new RoleConfig(true, null)));
  }

  public CheckerCheckJob build(
      ConfigService config,
      OrchestratorPaths paths,
      CheckerReads reader,
      CheckerOutcomes outcomes,
      TicketTexts tickets,
      CodeHost codeHost,
      Clock clock) {
    return new CheckerCheckJob(
        settings(config, paths),
        prompts(paths, tickets, clock),
        reader,
        new CheckerRecords(paths.markerPaths(), paths.olderPlacements(), clock, "acceptance"),
        outcomes,
        new CheckerDeployJobs(codeHost));
  }

  public CheckerDeclineJob buildDecline(
      ConfigService config,
      OrchestratorPaths paths,
      CheckerReads reader,
      CheckerRecords records,
      CheckerOutcomes outcomes,
      TicketTexts tickets,
      Clock clock) {
    return new CheckerDeclineJob(
        settings(config, paths), prompts(paths, tickets, clock), reader, records, outcomes);
  }

  private RoleSettings settings(ConfigService config, OrchestratorPaths paths) {
    return new RoleSettings(RoleDefinitions.fromFile(roleFile), config, paths);
  }

  private CheckerPrompts prompts(OrchestratorPaths paths, TicketTexts tickets, Clock clock) {
    return new CheckerPrompts(
        RoleDefinitions.fromFile(roleFile), new RoleFiles(paths, "acceptance"), tickets, clock);
  }
}
