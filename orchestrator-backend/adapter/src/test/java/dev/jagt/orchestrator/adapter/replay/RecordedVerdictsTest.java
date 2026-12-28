package dev.jagt.orchestrator.adapter.replay;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecordedVerdictsTest {

  @Test
  void answersRoleReadWithTheVerdictThatRoleGaveInTheRound(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":1,"role":"architect","judgement":{"failure":"","verdict":"not ready","findings":[],"question":"","premises":[],"newTask":""}}
        {"type":"verdict","round":1,"role":"QA","judgement":{"failure":"","verdict":"ready","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read =
        verdicts.answer("<role>You are the QA of jagt's unattended reviewer</role>").orElseThrow();

    assertThat(read.verdict()).isEqualTo(Verdict.READY);
  }

  @Test
  void answersQuestionWithTheRecordedDecisionAsItsFinding(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"answer","question":"Keep the empty argument?","decision":"Greet World too."}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read =
        verdicts
            .answer(
                "<role>You stand in for the human on task ABC-1.</role>\n"
                    + RoundReviewer.QUESTION_LEAD
                    + "\n<question>\nKeep it?\n</question>")
            .orElseThrow();

    assertThat(read.findings())
        .extracting(RoundReviewer.Finding::issue)
        .containsExactly("Greet World too.");
  }

  @Test
  void endsTheReplayWhenTheMasterAnswersPastTheRecording(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();

    new RecordedVerdicts(recording)
        .answer(RoundReviewer.QUESTION_LEAD + "\n<question>\nKeep it?\n</question>");

    assertThat(recording.diverged()).isTrue();
  }

  @Test
  void endsTheReplayWhenTheMasterReadsPastTheRecording(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();

    new RecordedVerdicts(recording).answer("<role>You judge the plan of task ABC-1</role>");

    assertThat(recording.diverged()).isTrue();
  }

  @Test
  void answersFromTheEarliestRoundLeftEvenWhereLaterRoundHoldsTheRoleNamed(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":1,"role":"architect","judgement":{"failure":"","verdict":"not ready","findings":[],"question":"","premises":[],"newTask":""}}
        {"type":"verdict","round":2,"role":"QA","judgement":{"failure":"","verdict":"ready","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read =
        verdicts.answer("<role>You are the QA of jagt's unattended reviewer</role>").orElseThrow();

    assertThat(read.verdict()).isEqualTo(Verdict.NOT_READY);
  }

  @Test
  void codeReviewReadGetsTheCodeReviewersVerdictWhereMasterVerdictsComeFirst(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":2,"role":"QA","judgement":{"failure":"","verdict":"ready","findings":[],"question":"","premises":[],"newTask":""}}
        {"type":"verdict","round":2,"role":"code-reviewer","judgement":{"failure":"","verdict":"not ready","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read =
        verdicts
            .answer(RoundReviewer.REVIEW_LEAD + "https://h/a/b/pull/7, checked out")
            .orElseThrow();

    assertThat(read.verdict()).isEqualTo(Verdict.NOT_READY);
  }

  @Test
  void masterReadNeverTakesTheCodeReviewersVerdict(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":2,"role":"code-reviewer","judgement":{"failure":"","verdict":"not ready","findings":[],"question":"","premises":[],"newTask":""}}
        {"type":"verdict","round":2,"role":"QA","judgement":{"failure":"","verdict":"ready","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read = verdicts.answer("<role>You judge the plan of task ABC-1</role>").orElseThrow();

    assertThat(read.verdict()).isEqualTo(Verdict.READY);
  }

  @Test
  void answerToThreadGetsTheBotAnswerVerdict(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(
        file,
        """
        {"type":"verdict","round":1,"role":"bot-answer","judgement":{"failure":"","verdict":"question","findings":[],"question":"","premises":[],"newTask":""}}
        """);
    RecordedVerdicts verdicts = new RecordedVerdicts(recording().withFile(file).build());

    Judgement read =
        verdicts.answer(RoundReviewer.ANSWER_LEAD + "https://h/a/b/pull/7. Answer").orElseThrow();

    assertThat(read.verdict()).isEqualTo(Verdict.QUESTION);
  }

  @Test
  void endsTheReplayWhenTheCodeReviewerReadsPastTheRecording(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();

    new RecordedVerdicts(recording).answer(RoundReviewer.REVIEW_LEAD + "https://h/a/b/pull/7");

    assertThat(recording.diverged()).isTrue();
  }
}
