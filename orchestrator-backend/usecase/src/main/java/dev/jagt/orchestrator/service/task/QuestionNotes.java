package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.plan.NoteChoices;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;

/** The options a session wrote in its notes for the question it asks. */
@Slf4j
final class QuestionNotes {

  private QuestionNotes() {}

  static NoteChoices of(TaskState task) {
    String worktree = task.placement().worktreePath();
    boolean asks = task.standing().report() == AgentReport.QUESTION;
    if (!asks || worktree == null || worktree.isBlank()) {
      return NoteChoices.NONE;
    }
    Path notes = Path.of(worktree).resolve(Artifact.NOTES.fileName());
    if (!Files.isRegularFile(notes)) {
      return NoteChoices.NONE;
    }
    try {
      return NoteChoices.parse(Files.readString(notes));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("task notes read failed")
          .addKeyValue("file", Artifact.NOTES.fileName())
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "no options shown")
          .log();
      return NoteChoices.NONE;
    }
  }
}
