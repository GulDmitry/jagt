package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.replay.RecordedVerdicts;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Round;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayRoundReviewerTest {

  @Test
  void replayedReadAnswersWithTheVerdictTheRecordingHeldAtNoCost(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":1,"role":"QA","judgement":{"failure":"","verdict":"ready","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    ReplayRoundReviewer reviewer =
        new ReplayRoundReviewer(new RecordedVerdicts(recording().withFile(file).build()));

    Answer<Judgement> answer =
        reviewer.review(
            new Round(
                "",
                "<role>You are the QA</role>",
                List.of(),
                "",
                Round.Reader.CHECKER,
                AssistantCallKind.MASTER_REVIEW));

    assertThat(answer.facts().orElseThrow().verdict()).isEqualTo(RoundReviewer.Verdict.READY);
    assertThat(answer.usage().isNone()).isTrue();
  }

  @Test
  void readPastTheRecordingIsFailedJudgementNamingWhy(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    ReplayRoundReviewer reviewer =
        new ReplayRoundReviewer(new RecordedVerdicts(recording().withFile(file).build()));

    Answer<Judgement> answer =
        reviewer.review(
            new Round(
                "",
                "<role>You are the QA</role>",
                List.of(),
                "",
                Round.Reader.CHECKER,
                AssistantCallKind.MASTER_REVIEW));

    assertThat(answer.facts().orElseThrow().failure())
        .isEqualTo("the recording holds no verdict for this read");
  }

  @Test
  void replayedReadLoadsTheMcpServerSoTicketTheRoundDoesNotQuoteStaysReadable(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    ReplayRoundReviewer reviewer =
        new ReplayRoundReviewer(new RecordedVerdicts(recording().withFile(file).build()));

    assertThat(reviewer.loadsMcpServer()).isTrue();
  }
}
