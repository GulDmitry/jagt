package dev.jagt.orchestrator.service.role;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.role.CheckerRole;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.role.folder.RoleFolders;
import dev.jagt.orchestrator.service.role.folder.StandingRole;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The roles under {@code roles/<id>/} whose {@code role.yml} (the human's copy over the shipped
 * {@code .dist}, else the {@code .dist}) compiles and composes into the task chart, installed as
 * the chart's roles; one that does not is skipped with its reason.
 */
@Component
public final class InstalledRoles {

  private final List<RoleDefinition> definitions = new ArrayList<>();
  private final List<Problem> skipped = new ArrayList<>();
  private final List<String> readers;

  public InstalledRoles(OrchestratorPaths paths) {
    readers = RoleFolders.readersIn(paths.root().resolve("roles"));
    for (Path folder : RoleFolders.folders(paths.root().resolve("roles"))) {
      install(folder);
    }
  }

  private void install(Path folder) {
    List<String> refused = new ArrayList<>();
    Optional<RoleDefinition> standing = StandingRole.standingIn(folder, refused);
    standing.ifPresent(definitions::add);
    if (!refused.isEmpty()) {
      skipped.add(
          new Problem(
              "roles/" + folder.getFileName(),
              String.join("; ", refused)
                  + (standing.isPresent() ? "; the shipped file stands" : "")));
    }
  }

  /** The chart composition of the standing roles. */
  public Composition composition() {
    return Composition.of(checkers());
  }

  /** Every point there is: the built-in ones and those the standing roles declare. */
  public List<Point> points() {
    return Points.all(checkers());
  }

  private List<CheckerRole> checkers() {
    return definitions.stream().map(StandingRole::checker).toList();
  }

  public List<RoleDefinition> definitions() {
    return List.copyOf(definitions);
  }

  public List<Problem> skipped() {
    return List.copyOf(skipped);
  }

  /** Folders holding a brief and no {@code role.yml}: a role that reads, never a checker. */
  public List<String> readers() {
    return List.copyOf(readers);
  }

  public Optional<RoleDefinition> find(String id) {
    return definitions.stream().filter(role -> role.id().equals(id)).findFirst();
  }
}
