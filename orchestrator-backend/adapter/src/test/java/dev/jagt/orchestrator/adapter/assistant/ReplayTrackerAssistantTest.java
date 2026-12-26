package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.replay.RecordedReads;
import dev.jagt.orchestrator.adapter.replay.Recording;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayTrackerAssistantTest {

  @Test
  void replayReadsTheTicketAsTheRunsModelAnsweredIt(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"TICKET_READ","ref":"ABC-1","answer":{"exists":true,"key":"ABC-1","title":"Fix the widget"}}
        """);
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<TicketFacts> answer = assistant.readTicket("ABC-1", List.of());

    assertThat(answer.facts().orElseThrow().title()).isEqualTo("Fix the widget");
  }

  @Test
  void replayHasNoTicketWhereTheRunNeverReadOneAndDiverges(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();
    ReplayTrackerAssistant assistant = new ReplayTrackerAssistant(new RecordedReads(recording));

    Billed<TicketFacts> answer = assistant.readTicket("ABC-1", List.of());

    assertThat(answer.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(recording.diverged()).isTrue();
  }

  @Test
  void replayHasNoTicketWhereTheRecordedReadFailedAndKeepsItsCause(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"TICKET_READ","ref":"ABC-1","answer":{"failure":"tracker unreachable"}}
        """);
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<TicketFacts> answer = assistant.readTicket("ABC-1", List.of());

    assertThat(answer.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(answer.failure()).isEqualTo("tracker unreachable");
  }

  @Test
  void replayWritesNothingToTheTrackerBecauseRecordingsHoldNoWrite(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Answer<Boolean> answer = assistant.write("ABC-1", new TrackerWrite("Done", "note"));

    assertThat(answer).isEqualTo(Answer.unavailable());
  }

  @Test
  void replayReadsTheTicketTextTheMasterReviewedStripped(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"TICKET_TEXT","ref":"ABC-1","answer":{"text":"  Greet World.  "}}
        """);
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<TicketCopy> answer = assistant.readTicketText("ABC-1");

    assertThat(answer.facts().map(TicketCopy::text)).contains("Greet World.");
  }

  @Test
  void replayHasNoTicketTextWhereTheRecordedTextWasBlank(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"TICKET_TEXT","ref":"ABC-1","answer":{"text":"   "}}
        """);
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<TicketCopy> answer = assistant.readTicketText("ABC-1");

    assertThat(answer.reading()).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void replayFindsTheCandidatesIntakeRecordedForAnyQuery(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"read","kind":"INTAKE","ref":"assignee = me","answer":{"keys":["ABC-1"," ABC-2 ",""]}}
        """);
    ReplayTrackerAssistant assistant =
        new ReplayTrackerAssistant(new RecordedReads(recording().withFile(file).build()));

    Billed<List<String>> answer = assistant.findCandidates("another query");

    assertThat(answer.facts().orElseThrow()).containsExactly("ABC-1", "ABC-2");
  }
}
