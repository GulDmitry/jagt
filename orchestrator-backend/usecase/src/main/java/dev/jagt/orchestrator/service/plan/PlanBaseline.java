package dev.jagt.orchestrator.service.plan;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.worktree.LineChange;
import dev.jagt.orchestrator.port.worktree.LineDiff;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The plan of a task as it was when last approved, kept in jagt's own root where no session edits
 * it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlanBaseline {

  private final OrchestratorPaths paths;
  private final TaskArtifacts artifacts;
  private final LineDiff diff;

  /** The plan in the worktree now becomes the baseline; a worktree with no plan leaves none. */
  public void keep(String taskId) {
    Path file = file(taskId);
    try {
      try {
        KeptRecords.write(file, artifacts.read(taskId, Artifact.PLAN.fileName()))
            .orThrow("could not keep the approved plan of " + taskId);
      } catch (TaskArtifacts.ArtifactAbsent _) {
        Files.deleteIfExists(file);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("could not keep the approved plan of " + taskId, e);
    }
  }

  /** What `plan` changed since the last approval; nothing while no plan was approved. */
  public LineChange since(String taskId, String plan) {
    String approved = approved(taskId);
    return approved.isEmpty() ? LineChange.none() : diff.between(approved, plan);
  }

  /** The plan as last approved; blank while none was. */
  public String approved(String taskId) {
    Path file = file(taskId);
    if (!Files.isRegularFile(file)) {
      return "";
    }
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("could not read the approved plan of " + taskId, e);
    }
  }

  public void forget(String taskId) {
    try {
      Files.deleteIfExists(file(taskId));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("plan baseline forget failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "a later task on this id diffs its plan against the old one")
          .log();
    }
  }

  private Path file(String taskId) {
    return paths.planBaseline(taskId);
  }
}
