package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The one read of a context file: a task opened before the instruction ledger has an empty ledger
 * and a file, whose text becomes its first standing instruction.
 */
@Component
public class ContextMigration {

  Optional<String> legacyText(TaskState task) {
    if (!task.instructions().entries().isEmpty()) {
      return Optional.empty();
    }
    Path file = Path.of(task.placement().worktreePath()).resolve(Artifact.CONTEXT.fileName());
    return FileIo.read(file).filter(text -> !text.isBlank());
  }
}
