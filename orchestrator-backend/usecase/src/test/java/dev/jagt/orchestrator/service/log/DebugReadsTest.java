package dev.jagt.orchestrator.service.log;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DebugReadsTest {

  @Test
  void returnsTheLastLinesOfTheStopRecord(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(root.resolve("records/stops.jsonl"), "one\ntwo\nthree\n");

    assertThat(
            new DebugReads(
                    new RecordPaths(new Layout(root, root.resolve("state.json"))),
                    mock(StateService.class),
                    sessionRoles().build(),
                    mock(ThreadDump.class))
                .stops(2))
        .isEqualTo("two\nthree");
  }

  @Test
  void returnsTheLinesOfRecordHoldingMalformedByte(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("records"));
    Files.write(
        root.resolve("records/stops.jsonl"),
        new byte[] {
          'o', 'n', 'e', '\n', 't', 'w', (byte) 0xC3, '\n', 't', 'h', 'r', 'e', 'e', '\n'
        });

    assertThat(
            new DebugReads(
                    new RecordPaths(new Layout(root, root.resolve("state.json"))),
                    mock(StateService.class),
                    sessionRoles().build(),
                    new ThreadDump())
                .stops(3))
        .isEqualTo("one\ntw�\nthree");
  }

  @Test
  void returnsTheReviewedStopsBesideTheStateFile(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(root.resolve("records/stops-reviewed.jsonl"), "verdict\n");

    assertThat(
            new DebugReads(
                    new RecordPaths(new Layout(root, root.resolve("state.json"))),
                    mock(StateService.class),
                    sessionRoles().build(),
                    new ThreadDump())
                .stopsReviewed(5))
        .isEqualTo("verdict");
  }

  @Test
  void answersEmptyAndCreatesNothingWhereTheRecordDoesNotExistYet(@TempDir Path root)
      throws IOException {
    String read =
        new DebugReads(
                new RecordPaths(new Layout(root, root.resolve("state.json"))),
                mock(StateService.class),
                sessionRoles().build(),
                new ThreadDump())
            .stops(5);

    try (Stream<Path> left = Files.list(root)) {
      assertThat(read).isEmpty();
      assertThat(left.toList()).isEqualTo(List.of());
    }
  }

  @Test
  void leavesTheRecordAndTheSessionUntouchedByAnyRead(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("records"));
    Files.writeString(root.resolve("records/stops.jsonl"), "one\ntwo\n");
    StateService state = mock(StateService.class);
    AgentTranscript runtime = mock(AgentTranscript.class);
    DebugReads reads =
        new DebugReads(
            new RecordPaths(new Layout(root, root.resolve("state.json"))),
            state,
            sessionRoles().withTranscript(runtime).build(),
            new ThreadDump());

    reads.stops(1);
    reads.stopsReviewed(1);

    assertThat(Files.readString(root.resolve("records/stops.jsonl"))).isEqualTo("one\ntwo\n");
    verifyNoInteractions(state, runtime);
  }

  @Test
  void returnsTheThreadDumpForThreads() {
    ThreadDump dump = mock(ThreadDump.class);
    when(dump.read()).thenReturn("every thread");

    String read =
        new DebugReads(
                mock(RecordPaths.class), mock(StateService.class), sessionRoles().build(), dump)
            .threads();

    assertThat(read).isEqualTo("every thread");
  }

  @Test
  void keepsTheStartOfThreadDumpPastItsCapAndCountsTheRest() {
    ThreadDump dump = mock(ThreadDump.class);
    when(dump.read()).thenReturn("t".repeat(DebugReads.MAX_THREAD_CHARS + 5));

    String read =
        new DebugReads(
                mock(RecordPaths.class), mock(StateService.class), sessionRoles().build(), dump)
            .threads();

    assertThat(read).isEqualTo("t".repeat(DebugReads.MAX_THREAD_CHARS) + "… 5 more characters");
  }

  @Test
  void returnsTheConversationTailOfTheTasksWorktree(@TempDir Path root) {
    TaskState task = aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    StateService state = mock(StateService.class);
    when(state.canonicalTaskId("a1")).thenReturn("ABC-1");
    when(state.task("ABC-1")).thenReturn(Optional.of(task));
    AgentTranscript runtime = mock(AgentTranscript.class);
    when(runtime.conversationTail(Path.of("/wt"), 50, Set.of()))
        .thenReturn(new Reading.Read<>("tail"));

    assertThat(
            new DebugReads(
                    new RecordPaths(new Layout(root, root.resolve("state.json"))),
                    state,
                    sessionRoles().withTranscript(runtime).build(),
                    new ThreadDump())
                .transcript("a1", 50))
        .isEqualTo("tail");
  }
}
