package dev.jagt.orchestrator.service.scenario;

import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.service.role.RoleSettings;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TicketScenarios {

  private final RoleSettings acceptSettings;

  /**
   * Blank unless acceptance is enabled: then the environments a bug reproduces on, and the task's
   * scenarios file where the workspace holds one.
   */
  public String briefingLine(String taskId) {
    RoleOptions acceptance = acceptSettings.load();
    if (!acceptance.enabled()) {
      return "";
    }
    return environmentsLine(acceptance) + scenariosLine(acceptance, taskId);
  }

  private static String environmentsLine(RoleOptions acceptance) {
    if (acceptance.environments().isEmpty()) {
      return "";
    }
    return "\n\n<environments>\nA bug's `## Reproduction` runs on one of these: "
        + acceptance.environments().stream()
            .map(RoleOptions.Environment::url)
            .collect(Collectors.joining(", "))
        + ".\n</environments>";
  }

  private static String scenariosLine(RoleOptions acceptance, String taskId) {
    return acceptance
        .workspacePath()
        .map(workspace ->
            workspace.resolve(acceptance.layout().scenarios()).resolve(taskId + ".md").normalize())
        .filter(Files::isRegularFile)
        .map(TicketScenarios::line)
        .orElse("");
  }

  private static String line(Path file) {
    return "\n\n<scenarios>\nAcceptance wrote this ticket's scenarios: "
        + file
        + ". Copy its open rows into `plan.md`'s `## Acceptance criteria`.\n</scenarios>";
  }
}
