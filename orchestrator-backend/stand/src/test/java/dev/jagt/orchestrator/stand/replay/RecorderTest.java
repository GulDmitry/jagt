package dev.jagt.orchestrator.stand.replay;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Answered;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Called;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Judged;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Opened;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Pushed;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Read;
import dev.jagt.orchestrator.adapter.replay.RecordingLine.Wrote;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecorderTest {

  @Test
  void recordsEachMoveUnderTheTurnItAnsweredAndRestampedVerdictOnce() throws Exception {
    Path root = Path.of(RecorderTest.class.getResource("/runs/recorded").toURI());

    List<RecordingLine> recorded = Recorder.record(root, Duration.ofSeconds(5));

    assertThat(recorded)
        .extracting(line ->
            switch (line) {
              case null -> throw new IllegalArgumentException("a recorded line is never null");
              case Read r -> "read " + r.kind();
              case Called c -> "call " + c.turn() + " " + c.arguments().path("status").asString();
              case Wrote w -> "tree " + w.turn() + " " + w.files().keySet();
              case Opened o -> "turn " + o.turn() + " " + o.step();
              case Judged j -> "verdict " + j.round() + " " + j.role();
              case Pushed p -> "push " + p.turn();
              case Answered a -> "answer " + a.question();
            })
        .containsExactly(
            "read TICKET_READ",
            "call 0 IN_PROGRESS",
            "tree 0 [task_notes.md]",
            "call 0 REVIEW_PENDING",
            "turn 1 ship",
            "turn 2 deploy",
            "verdict 7 QA");
  }

  @Test
  void recordsEachDecisionTheMasterGaveQuestionOnceAndNoTreeOfItsOwn() throws Exception {
    Path root = Path.of(RecorderTest.class.getResource("/runs/answered").toURI());

    List<RecordingLine> recorded = Recorder.record(root, Duration.ofSeconds(5));

    assertThat(recorded)
        .containsExactly(
            new Answered(
                "Keep the empty argument?", "Greet World too, since an empty name reads as none."),
            new Answered("Touch the README?", "No, the ticket does not ask."));
  }
}
