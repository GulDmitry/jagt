package dev.jagt.orchestrator.capability.done;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.plan.PlanBaseline;
import dev.jagt.orchestrator.service.worktree.FileIo;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** What a retired task leaves in its data folder: all of it, but a checkout git still holds. */
@Component
@RequiredArgsConstructor
@Slf4j
public class KeptTaskFiles {

  private final KeptTicketTexts tickets;
  private final PlanBaseline baseline;
  private final OrchestratorPaths paths;

  public void forget(String taskId) {
    tickets.forget(taskId);
    baseline.forget(taskId);
    removeFolder(taskId);
  }

  private void removeFolder(String taskId) {
    Path folder = paths.task(taskId);
    try {
      if (!holdsCheckout(folder.resolve("worktrees"))) {
        FileIo.deleteTree(folder);
      }
    } catch (IOException | UncheckedIOException e) {
      log.atWarn()
          .setMessage("task folder delete failed")
          .addKeyValue("task", taskId)
          .addKeyValue("path", folder)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the folder stays until deleted by hand")
          .log();
    }
  }

  private static boolean holdsCheckout(Path worktrees) throws IOException {
    if (!Files.isDirectory(worktrees)) {
      return false;
    }
    try (DirectoryStream<Path> children = Files.newDirectoryStream(worktrees)) {
      for (Path child : children) {
        if (Files.exists(child.resolve(".git"))) {
          return true;
        }
      }
    }
    return false;
  }
}
