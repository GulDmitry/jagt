package dev.jagt.orchestrator.job.checker.wiring;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.service.role.RoleKit;
import dev.jagt.orchestrator.service.role.RoleSettings;
import java.util.List;

public record TestRoleKitsBuilder() {

  public static TestRoleKitsBuilder roleKits() {
    return new TestRoleKitsBuilder();
  }

  public List<RoleKit> build(OrchestratorPaths paths, ConfigService config) {
    return new InstalledRoles(paths)
        .definitions().stream()
            .map(role ->
                new RoleKit(new RoleSettings(role, config, paths), new RoleFiles(paths, role.id())))
            .toList();
  }
}
