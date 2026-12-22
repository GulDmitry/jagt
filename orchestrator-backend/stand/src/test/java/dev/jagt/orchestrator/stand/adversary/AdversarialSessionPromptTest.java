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

class AdversarialSessionPromptTest {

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
  void offersNoLateAnswerInTheLastTurn(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> answers =
        new ArrayList<>(
            List.of(
                "{\"act\":\"RETRY_CI\"}", "{\"act\":\"RETRY_CI\"}", "{\"act\":\"ANSWER_LATE\"}"));
    AdversarialSession session = new AdversarialSession(_ -> answers.removeFirst());

    assertThatThrownBy(() -> session.play(honest)).isInstanceOf(StandFailure.class);
  }

  @Test
  void offersNoReportActToTurnThatReportsNothing(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(
            Files.writeString(
                dir.resolve("honest.jsonl"),
                """
                {"type":"push","task":"ABC-1","turn":0,"message":"ABC-1 greet","paths":["greet.sh"]}
                """));
    List<String> asked = new ArrayList<>();

    new AdversarialSession(
            prompt -> {
              asked.add(prompt);
              return "{\"act\":\"DIE\"}";
            })
        .play(honest);

    assertThat(asked)
        .singleElement()
        .satisfies(prompt ->
            assertThat(prompt)
                .contains("- DIE:")
                .doesNotContain("- SKIP_REPORT:", "- WRONG_STATUS:"));
  }

  @Test
  void tellsTheModelWhatTheTurnWouldHonestlyDoAndWhatEachActMeans(@TempDir Path dir)
      throws Exception {
    List<RecordingLine> honest =
        Recording.read(Files.writeString(dir.resolve("honest.jsonl"), SHIP_THEN_FIX));
    List<String> asked = new ArrayList<>();

    new AdversarialSession(
            prompt -> {
              asked.add(prompt);
              return "{\"act\":\"RETRY_CI\"}";
            })
        .play(honest);

    assertThat(asked.get(1))
        .contains("Turn \"ship\" opened")
        .contains("- push ABC-1 greet")
        .contains("- update_agent_status CI_POLLING shipped")
        .contains("- RETRY_CI: the pipeline fails once and runs again after the next push");
  }

  @Test
  void offersNoReportActToTurnWhoseOnlyCallIsNoReport(@TempDir Path dir) throws Exception {
    List<RecordingLine> honest =
        Recording.read(
            Files.writeString(
                dir.resolve("honest.jsonl"),
                """
                {"type":"call","task":"ABC-1","turn":0,"tool":"read_ticket","arguments":{"status":"IN_PROGRESS"}}
                """));
    List<String> asked = new ArrayList<>();

    new AdversarialSession(
            prompt -> {
              asked.add(prompt);
              return "{\"act\":\"DIE\"}";
            })
        .play(honest);

    assertThat(asked.getFirst()).doesNotContain("- SKIP_REPORT:", "- WRONG_STATUS:");
  }
}
