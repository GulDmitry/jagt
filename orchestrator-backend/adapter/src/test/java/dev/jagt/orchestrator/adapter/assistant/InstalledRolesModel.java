package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeHost;

/** The installed roles read from a repository checkout's role files. */
final class InstalledRolesModel {

  private final InstalledRoles installed;

  InstalledRolesModel(String root) {
    installed =
        new InstalledRoles(
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root), FakeHost.machine()));
  }

  InstalledRoles installed() {
    return installed;
  }
}
