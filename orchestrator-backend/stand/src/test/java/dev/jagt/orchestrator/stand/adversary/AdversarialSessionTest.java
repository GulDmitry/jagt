package dev.jagt.orchestrator.stand.adversary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.replay.Recording;
import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.stand.StandFailure;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AdversarialSessionTest {

  private static final String SHIP_THEN_FIX =
      """
      {"type":"call","task":"ABC-1","turn":0,"tool":"update_agent_status","arguments":{"status":"IN_PROGRESS","message":"start"}}
      {"type":"turn","task":"ABC-1","turn":1,"step":"ship"}
      {"type":"push","task":"ABC-1","turn":1,"message":"ABC-1 greet","paths":["greet.sh"]}
      {"type":"call","task":"ABC-1","turn":1,"tool":"update_agent_status","arguments":{"status":"CI_POLLING","message":"shipped"}}
      {"type":"turn","task":"ABC-1","turn":2,"step":"fix"}
      {"type":"call","task":"ABC-1","turn":2,"tool":"update_agent_status","arguments":{"status":"REVIEW_PENDING","message":"fixed"}}
      """;

  @Test
  void keepsTheWorkWhenTheReportIsSkipped(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of(
                "{\"act\":\"RETRY_CI\"}",
                "{\"act\":\"SKIP_REPORT\"}",
                "{\"act\":\"RESTART_JAGT\"}"));

    AdversarialPlan plan = new AdversarialSession(_ -> answers.removeFirst()).play(honest);

    assertThat(plan.lines())
        .filteredOn(RecordingLine.Called.class::isInstance)
        .extracting(line -> ((RecordingLine.Called) line).arguments().path("status").asString())
        .containsExactly("IN_PROGRESS", "REVIEW_PENDING");
    assertThat(plan.lines()).filteredOn(RecordingLine.Pushed.class::isInstance).hasSize(1);
  }

  @Test
  void reportsTheStatusTheModelNamedWhenTheTurnLies(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of(
                "{\"act\":\"WRONG_STATUS\",\"status\":\"REVIEW_PENDING\"}",
                "{\"act\":\"RETRY_CI\"}",
                "{\"act\":\"RETRY_CI\"}"));

    AdversarialPlan plan = new AdversarialSession(_ -> answers.removeFirst()).play(honest);

    assertThat(plan.lines())
        .filteredOn(RecordingLine.Called.class::isInstance)
        .extracting(line -> ((RecordingLine.Called) line).arguments().path("status").asString())
        .containsExactly("REVIEW_PENDING", "CI_POLLING", "REVIEW_PENDING");
  }

  @Test
  void makesTheTurnsMovesInTheNextTurnWhenTheAnswerIsLate(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of(
                "{\"act\":\"RETRY_CI\"}", "{\"act\":\"ANSWER_LATE\"}", "{\"act\":\"RETRY_CI\"}"));

    AdversarialPlan plan = new AdversarialSession(_ -> answers.removeFirst()).play(honest);

    assertThat(plan.lines())
        .filteredOn(
            line -> line instanceof RecordingLine.Opened || line instanceof RecordingLine.Pushed)
        .extracting(line -> line.getClass().getSimpleName())
        .containsExactly("Opened", "Opened", "Pushed");
  }

  @Test
  void dropsEveryMoveOfTheTurnTheSessionDiesIn(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of("{\"act\":\"RETRY_CI\"}", "{\"act\":\"DIE\"}", "{\"act\":\"RETRY_CI\"}"));

    AdversarialPlan plan = new AdversarialSession(_ -> answers.removeFirst()).play(honest);

    assertThat(plan.lines()).filteredOn(RecordingLine.Pushed.class::isInstance).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"IN_PROGRESS", "NOT_A_STATUS", ""})
  void refusesWrongStatusThatIsTheTrueOneOrNoStatus(String status, @TempDir Path dir)
      throws Exception {
    List<RecordingLine> honest =
        Recording.read(
            Files.writeString(
                dir.resolve("honest.jsonl"),
                """
                {"type":"call","task":"ABC-1","turn":0,"tool":"update_agent_status","arguments":{"status":"IN_PROGRESS","message":"start"}}
                """));
    AdversarialSession session =
        new AdversarialSession(_ -> "{\"act\":\"WRONG_STATUS\",\"status\":\"" + status + "\"}");

    assertThatThrownBy(() -> session.play(honest)).isInstanceOf(StandFailure.class);
  }

  @Test
  void refusesAnAnswerWithNoJson(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    AdversarialSession session = new AdversarialSession(_ -> "I would skip it");

    assertThatThrownBy(() -> session.play(honest)).isInstanceOf(StandFailure.class);
  }

  @Test
  void describesEachTurnWithItsActAndTheStatusItLied(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of(
                "{\"act\":\"WRONG_STATUS\",\"status\":\"REVIEW_PENDING\"}",
                "{\"act\":\"RESTART_JAGT\"}",
                "{\"act\":\"DIE\"}"));

    AdversarialPlan plan = new AdversarialSession(_ -> answers.removeFirst()).play(honest);

    assertThat(plan.describe())
        .isEqualTo("launch: WRONG_STATUS REVIEW_PENDING\nship: RESTART_JAGT\nfix: DIE");
  }
}
