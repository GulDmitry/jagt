package dev.jagt.orchestrator.adapter.replay;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplaySessionsTurnTest {

  private static final int FEW_TICKS = 4;
  private static final long WAIT_MILLIS = 10_000;

  private static final String SHIP_AND_PUSH =
      """
      {"type":"turn","task":"ABC-1","turn":1,"step":"ship"}
      {"type":"push","task":"ABC-1","turn":1,"message":"Fix the widget","paths":["a.txt"]}
      """;

  private final Checkers checkers = new Checkers(new TaskChart(Composition.builtIn()));
  private final TaskState newTask = TaskStateBuilder.of("p", "/work/ABC-1", TaskStatus.NEW).build();
  private final TaskStore tasks = mock(TaskStore.class);
  private final ReplayMoves moves = mock(ReplayMoves.class);
  private @Nullable ReplaySessions sessions;

  @AfterEach
  void stopTheTicker() {
    if (sessions != null) {
      sessions.stop();
    }
  }

  @Test
  void turnNobodyOpenedYetIsNotAnsweredNorDivergence(@TempDir Path root) throws Exception {
    Path file = Files.writeString(root.resolve("recording.jsonl"), SHIP_AND_PUSH);
    Recording recording = recording().withFile(file).build();
    when(tasks.task("ABC-1")).thenReturn(Optional.of(newTask));
    sessions = new ReplaySessions(recording, tasks, moves, checkers);
    sessions.launched(Path.of("/work/ABC-1"));

    sessions.start();

    verify(tasks, timeout(WAIT_MILLIS).atLeast(FEW_TICKS)).task("ABC-1");
    verify(moves, never()).make(any(), any());
    assertThat(recording.diverged()).isFalse();
  }

  @Test
  void turnOpenedAtAnotherStepThanRecordedEndsTheReplayWithoutItsMoves(@TempDir Path root)
      throws Exception {
    Path file = Files.writeString(root.resolve("recording.jsonl"), SHIP_AND_PUSH);
    Recording recording = recording().withFile(file).build();
    Turn verifying = Turn.none().relayed("verify", "facts", "", 1);
    when(tasks.task("ABC-1"))
        .thenReturn(
            Optional.of(
                TaskStateBuilder.of("p", "/work/ABC-1", TaskStatus.IN_PROGRESS)
                    .work(wb -> wb.turn(verifying))
                    .build()));
    sessions = new ReplaySessions(recording, tasks, moves, checkers);
    sessions.launched(Path.of("/work/ABC-1"));

    sessions.start();

    verify(tasks, timeout(WAIT_MILLIS).atLeast(FEW_TICKS)).task("ABC-1");
    assertThat(recording.diverged()).isTrue();
    verify(moves, never()).make(any(), any());
  }

  @Test
  void turnCheckersReadHoldsIsNeitherAnsweredNorDivergence(@TempDir Path root) throws Exception {
    Path file = Files.writeString(root.resolve("recording.jsonl"), SHIP_AND_PUSH);
    Recording recording = recording().withFile(file).build();
    Turn checking = Turn.none().relayed("accept", "facts", "", 1);
    when(tasks.task("ABC-1"))
        .thenReturn(
            Optional.of(
                TaskStateBuilder.of("p", "/work/ABC-1", TaskStatus.DEPLOYED)
                    .work(wb -> wb.turn(checking))
                    .build()
                    .withWork(w ->
                        w.withRole("acceptance", RoleRecord.defaults().withReading("accept")))));
    sessions = new ReplaySessions(recording, tasks, moves, checkers);
    sessions.launched(Path.of("/work/ABC-1"));

    sessions.start();

    verify(tasks, timeout(WAIT_MILLIS).atLeast(FEW_TICKS)).task("ABC-1");
    assertThat(recording.diverged()).isFalse();
    verify(moves, never()).make(any(), any());
  }
}
