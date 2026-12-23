package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.service.role.InstalledRoles;

final class CheckerRoleTools {

  private CheckerRoleTools() {}

  static RoleDefinition.Tools of(InstalledRoles roles, String role) {
    return roles
        .find(role)
        .orElseThrow(() -> new IllegalStateException("no installed role " + role))
        .tools();
  }
}
