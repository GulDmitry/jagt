package dev.jagt.orchestrator.service.journal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.AppliedMove;
import dev.jagt.orchestrator.flow.Bookkeeping;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.HostMove;
import dev.jagt.orchestrator.flow.TaskMove;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class MoveJournalTest {

  private final ObjectMapper mapper = new JsonMapper();
  private final Clock clock = new FakeClock(Instant.ofEpochMilli(9_000));

  @Test
  void aLineReadsBackAsTheSameMoveWhetherNestedOrHostRead(@TempDir Path root) throws IOException {
    MoveJournal journal =
        new MoveJournal(
            mapper,
            clock,
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());
    AppliedMove passed =
        new AppliedMove("ABC-42", new TaskMove.Checked.Passed("qa", "abc123", true), 100);
    AppliedMove approval =
        new AppliedMove(
            "ABC-43",
            new HostMove.ApprovalRead(new Generation(Generation.Kind.HEAD, "t1"), true),
            200);

    journal.record(passed);
    journal.record(approval);

    List<String> lines = Files.readAllLines(root.resolve("records/moves.jsonl"));
    assertThat(lines).hasSize(2);
    assertThat(mapper.readValue(lines.get(0), AppliedMove.class)).isEqualTo(passed);
    assertThat(mapper.readValue(lines.get(1), AppliedMove.class)).isEqualTo(approval);
  }

  static Stream<Turn.Holder> holders() {
    return Stream.of(Turn.Holder.Fixed.HUMAN, new Turn.Holder.Role("qa"));
  }

  @ParameterizedTest
  @MethodSource("holders")
  void aWaitsNotedLineReadsBackWithItsHolder(Turn.Holder holder, @TempDir Path root)
      throws IOException {
    MoveJournal journal =
        new MoveJournal(
            mapper,
            clock,
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());
    AppliedMove noted =
        new AppliedMove("ABC-42", new Bookkeeping.WaitsNoted(holder, true, 300), 400);

    journal.record(noted);

    String line = Files.readString(root.resolve("records/moves.jsonl")).strip();
    assertThat(mapper.readValue(line, AppliedMove.class)).isEqualTo(noted);
  }

  @Test
  void stampsWithTheClockEveryMoveAppliedWithNoTime(@TempDir Path root) throws IOException {
    MoveJournal journal =
        new MoveJournal(
            mapper,
            clock,
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());

    journal.record(new AppliedMove("ABC-42", new TaskMove.HolderFirst(), 0));

    AppliedMove read =
        mapper.readValue(Files.readString(root.resolve("records/moves.jsonl")), AppliedMove.class);
    assertThat(read.at()).isEqualTo(9_000);
  }

  @Test
  void keepsNoMoveOfTaskWithNoAlias(@TempDir Path root) {
    MoveJournal journal =
        new MoveJournal(
            mapper,
            clock,
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString())
                        .withStateFile(root.resolve("state.json").toString()),
                    FakeHost.machine())
                .recordPaths());

    journal.record(new AppliedMove(null, new TaskMove.HolderFirst(), 100));

    assertThat(root.resolve("records/moves.jsonl")).doesNotExist();
  }
}
