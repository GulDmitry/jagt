package dev.jagt.orchestrator.service.relay;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.nio.file.Path;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The only writer of a task's context file: it renders the file from the task's instructions and
 * never reads it back.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InstructionWriter {

  static final String UNDER = "\n\n--- added by jagt; the instruction above still stands ---\n\n";

  private final StateService stateService;
  private final CarriedBlock carried;
  private final ContextMigration migration;
  private final Clock clock;

  /** Never pruned: a lock dropped while a writer holds it lets a second writer in. */
  private final ConcurrentMap<String, Object> locks = new ConcurrentHashMap<>();

  public void add(String taskId, String text, Placement placement) {
    synchronized (lock(taskId)) {
      if (placement == Placement.ADDED) {
        importLegacy(taskId);
      }
      stateService.reduce(
          taskId,
          (reducer, task) ->
              reducer.books().instructions().added(task, text, placement, clock.millis()));
      write(taskId, false);
    }
  }

  /** The file as the task's instructions stand, for a session about to start. */
  public void render(String taskId) {
    synchronized (lock(taskId)) {
      importLegacy(taskId);
      write(taskId, false);
    }
  }

  /** The file as the instructions stand, the old session's facts carried below them. */
  public void renderCarried(String taskId) {
    synchronized (lock(taskId)) {
      importLegacy(taskId);
      write(taskId, true);
    }
  }

  /** The session was told to read what is written. */
  public void told(String taskId) {
    stateService.reduce(
        taskId, (reducer, task) -> reducer.books().instructions().read(task, clock.millis()));
  }

  private Object lock(String taskId) {
    return locks.computeIfAbsent(taskId, _ -> new Object());
  }

  private void importLegacy(String taskId) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    migration
        .legacyText(task)
        .ifPresent(text ->
            stateService.reduce(
                taskId,
                (reducer, held) ->
                    reducer
                        .books()
                        .instructions()
                        .added(held, text, Placement.STANDING, clock.millis())));
  }

  private void write(String taskId, boolean withCarried) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    String standing =
        task.instructions().standing().stream()
            .map(Instruction::text)
            .collect(Collectors.joining(UNDER));
    if (standing.isBlank()) {
      return;
    }
    String rendered = withCarried ? carried.after(standing, task) : UntakenRound.in(task, standing);
    FileIo.write(
        Path.of(task.placement().worktreePath()).resolve(Artifact.CONTEXT.fileName()), rendered);
    // The opening line only: a brief runs to hundreds of lines.
    log.atInfo()
        .setMessage("instructions relayed")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("chars", rendered.length())
        .addKeyValue("said", OneLine.clipped(rendered.lines().findFirst().orElse("(empty)")))
        .log();
  }
}
