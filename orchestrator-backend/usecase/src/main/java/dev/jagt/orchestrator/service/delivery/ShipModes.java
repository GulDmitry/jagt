package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Who pushes a repository's branch and opens its request: the session, or jagt. */
@Component
@RequiredArgsConstructor
public class ShipModes {

  private final ConfigService configService;

  /** The project ships by jagt and has a code host to open the request on. */
  public boolean jagtShips(String project) {
    return declaredToShip(configService.load(), project);
  }

  /** Every repository of the task ships by jagt, so no push or host write is the session's. */
  public boolean jagtShipsAll(TaskState task) {
    ConfigFile config = configService.load();
    List<String> projects = task.placement().projects();
    return !projects.isEmpty() && projects.stream().allMatch(key -> declaredToShip(config, key));
  }

  private static boolean declaredToShip(ConfigFile config, String project) {
    ProjectConfig declared = config.projects().get(project);
    return declared != null && declared.branches().shipsByJagt() && !config.hasNoCodeHost(project);
  }
}
