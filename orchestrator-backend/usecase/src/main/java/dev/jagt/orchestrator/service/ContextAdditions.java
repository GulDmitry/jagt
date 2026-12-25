package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Writes an addition under what a task's context file still holds, so a pending one is kept. */
@Service
@RequiredArgsConstructor
public class ContextAdditions {

  private static final String UNDER =
      "\n\n--- added by jagt; the instruction above still stands ---\n\n";

  private final AgentWindows windows;
  private final RelayDelivery delivery;

  void write(String id, TaskState task, String addition) {
    synchronized (windows.contextLock(id)) {
      delivery.write(id, task, instructionsUnder(task, addition));
    }
  }

  private static String instructionsUnder(TaskState task, String addition) {
    Path contextFile =
        Path.of(task.placement().worktreePath()).resolve(Artifact.CONTEXT.fileName());
    String standing =
        FileIo.read(contextFile)
            .map(CarriedBlock::without)
            .map(held -> held.contains(UNDER) ? held.substring(0, held.indexOf(UNDER)) : held)
            .orElse("");
    return standing.isBlank() ? addition : standing + UNDER + addition;
  }
}
