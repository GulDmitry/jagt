package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.replay.RecordedReads;
import dev.jagt.orchestrator.adapter.replay.Recording;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayCodeHostAssistantTest {

  @Test
  void replayReadsTheMergeRequestAsTheRunsModelAnsweredIt(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"MR_READ","ref":"mr-1","answer":{"exists":true,"sourceBranch":"abc-1","targetBranch":"main","title":"Fix"}}
        """);
    ReplayCodeHostAssistant assistant =
        new ReplayCodeHostAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<MergeRequestFacts> answer = assistant.readMergeRequest("mr-1");

    assertThat(answer.facts().orElseThrow().sourceBranch()).isEqualTo("abc-1");
  }

  @Test
  void replayReadsTheReviewAsTheRunsModelAnsweredIt(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"REVIEW_SWEEP","ref":"mr-1","answer":{"exists":true,"approved":true,"pipelineStatus":"success"}}
        """);
    ReplayCodeHostAssistant assistant =
        new ReplayCodeHostAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<ReviewFacts> answer = assistant.readReview("mr-1");

    assertThat(answer.facts().orElseThrow().request().approved()).isTrue();
  }

  @Test
  void replayHasNoReviewWhereTheRunNeverSweptAndDiverges(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();
    ReplayCodeHostAssistant assistant = new ReplayCodeHostAssistant(new RecordedReads(recording));

    Billed<ReviewFacts> answer = assistant.readReview("mr-1");

    assertThat(answer.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(recording.diverged()).isTrue();
  }

  @Test
  void replayHasNoReviewWhereTheRecordedReadFailedAndKeepsItsCause(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"REVIEW_SWEEP","ref":"mr-1","answer":{"failure":"host unreachable"}}
        """);
    ReplayCodeHostAssistant assistant =
        new ReplayCodeHostAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<ReviewFacts> answer = assistant.readReview("mr-1");

    assertThat(answer.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(answer.failure()).isEqualTo("host unreachable");
  }
}
