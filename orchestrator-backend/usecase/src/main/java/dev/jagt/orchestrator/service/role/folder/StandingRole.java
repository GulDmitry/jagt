package dev.jagt.orchestrator.service.role.folder;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.config.role.RoleInvalid;
import dev.jagt.orchestrator.flow.role.CheckerRole;
import dev.jagt.orchestrator.flow.role.RolePointKind;
import dev.jagt.orchestrator.flow.role.Roles;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** The definition a role folder stands for, and the chart role it composes into. */
public final class StandingRole {

  private StandingRole() {}

  public static Optional<RoleDefinition> standingIn(Path folder, List<String> refused) {
    for (List<Path> layers : layerings(RoleFolders.files(folder))) {
      String file = layers.getLast().getFileName().toString();
      try {
        RoleDefinition role = RoleDefinitions.fromFiles(layers);
        String why = refusal(folder.getFileName().toString(), role);
        if (why.isEmpty()) {
          return Optional.of(role);
        }
        refused.add(file + ": " + why);
      } catch (RoleInvalid | org.yaml.snakeyaml.error.YAMLException invalid) {
        refused.add(file + ": " + invalid.getMessage());
      }
    }
    return Optional.empty();
  }

  private static List<List<Path>> layerings(List<Path> copyFirst) {
    return copyFirst.size() < 2
        ? List.of(copyFirst)
        : List.of(copyFirst.reversed(), List.of(copyFirst.getLast()));
  }

  private static String refusal(String folder, RoleDefinition role) {
    return folder.equals(role.id())
        ? Roles.lint(checker(role)).orElse("")
        : "its folder is " + folder + " but it names itself " + role.id();
  }

  public static CheckerRole checker(RoleDefinition role) {
    return new CheckerRole(
        role.id(),
        role.checking().jobs(),
        role.checking().readSteps(),
        role.points().stream().map(id -> RolePointKind.ofId(id).orElseThrow()).toList());
  }
}
