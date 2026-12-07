package dev.jagt.orchestrator.capability.deploy;

import dev.jagt.orchestrator.service.git.ForeignDeployWorktreeException;
import dev.jagt.orchestrator.service.git.NothingToDeployException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** What one advance of a deploy has landed, found idle or been blocked by so far. */
final class DeployProgress {

  private final Map<String, String> merged = new LinkedHashMap<>();
  private final List<String> nothingToDo = new ArrayList<>();
  private @Nullable NothingToDeployException idle;
  private @Nullable ForeignDeployWorktreeException obstacle;

  void land(String project, String commit) {
    merged.put(project, commit);
  }

  void idleAt(String project, NothingToDeployException cause) {
    nothingToDo.add(project);
    idle = idle == null ? cause : idle;
  }

  void obstructedBy(ForeignDeployWorktreeException cause) {
    obstacle = obstacle == null ? cause : obstacle;
  }

  Map<String, String> merged() {
    return merged;
  }

  List<String> nothingToDo() {
    return nothingToDo;
  }

  @Nullable NothingToDeployException idle() {
    return idle;
  }

  @Nullable ForeignDeployWorktreeException obstacle() {
    return obstacle;
  }
}
