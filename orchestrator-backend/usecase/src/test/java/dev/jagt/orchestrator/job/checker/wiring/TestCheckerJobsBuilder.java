package dev.jagt.orchestrator.job.checker.wiring;

import dev.jagt.orchestrator.config.session.RoleConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.role.RoleKit;
import dev.jagt.orchestrator.service.role.RoleKits;
import java.util.List;
import java.util.Map;

public record TestCheckerJobsBuilder() {

  public static TestCheckerJobsBuilder checkerJobs() {
    return new TestCheckerJobsBuilder();
  }

  public ConfigFile enabled(String role) {
    return ConfigFile.defaults().withRoles(Map.of(role, new RoleConfig(true, null)));
  }

  public CheckerJobs build(
      List<RoleKit> kits,
      CheckerReaders readers,
      CheckerActs acts,
      CheckerLedgers ledgers,
      CheckerOutsideReads outside) {
    return new CheckerJobs(new RoleKits(kits), readers, acts, ledgers, outside);
  }
}
