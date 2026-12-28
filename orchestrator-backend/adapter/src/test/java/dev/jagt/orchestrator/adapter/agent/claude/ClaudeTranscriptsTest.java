package dev.jagt.orchestrator.adapter.agent.claude;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.log.ConversationTail;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeTranscriptsTest {

  @Nested
  class SessionLogLocation {
    @Test
    void answersWhenTheNewestOfSessionsLogsWasLastAppendedTo(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("earlier.jsonl"), "{\"entrypoint\":\"cli\"}"),
          FileTime.fromMillis(1_700_000_000_000L));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("current.jsonl"), "{\"entrypoint\":\"cli\"}"),
          FileTime.fromMillis(1_700_000_600_000L));

      Reading<Long> at = ClaudeTranscripts.lastEntryMillis(root, Path.of("/wt/ABC-1-proj"));

      assertThat(at).isEqualTo(new Reading.Read<>(1_700_000_600_000L));
    }

    @Test
    void readsNoSignOfTheSessionFromHeadlessRunInItsDirectory(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.setLastModifiedTime(
          Files.writeString(
              logs.resolve("session.jsonl"),
              """
              {"type":"mode","mode":"normal"}
              {"type":"user","entrypoint":"cli"}
              """),
          FileTime.fromMillis(1_700_000_000_000L));
      Files.setLastModifiedTime(
          Files.writeString(
              logs.resolve("headless.jsonl"),
              """
              {"type":"user","entrypoint":"sdk-cli"}
              """),
          FileTime.fromMillis(1_700_000_600_000L));

      Reading<Long> at = ClaudeTranscripts.lastEntryMillis(root, Path.of("/wt/ABC-1-proj"));

      assertThat(at).isEqualTo(new Reading.Read<>(1_700_000_000_000L));
    }

    @Test
    void answersNothingWhereNoLogsForThatDirectoryExist(@TempDir Path root) {
      Reading<Long> at = ClaudeTranscripts.lastEntryMillis(root, Path.of("/wt/ABC-1-proj"));

      assertThat(at).isEqualTo(new Reading.Read<>(0L));
    }

    @Test
    void findsTheLogsOfSessionDirectoryReachedThroughSymlink(@TempDir Path root) throws Exception {
      Path real = Files.createDirectories(root.resolve("real").resolve("ABC-1-proj"));
      Files.createSymbolicLink(root.resolve("link"), root.resolve("real"));

      String throughTheLink = ClaudeTranscripts.slug(root.resolve("link").resolve("ABC-1-proj"));

      assertThat(throughTheLink).isEqualTo(ClaudeTranscripts.slug(real));
    }

    @Test
    @Tag("scenario:principles/a-session-record-that-cannot-be-read")
    void answersUnreadableRatherThanSilentWhereTheSessionKeptNoRecord(@TempDir Path root) {
      var said = ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of());

      assertThat(said).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    }

    @Test
    void readsNoSignOfTheSessionFromFileThatIsNotLog(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("session.jsonl"), "{\"entrypoint\":\"cli\"}"),
          FileTime.fromMillis(1_700_000_000_000L));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("notes.txt"), "{\"entrypoint\":\"cli\"}"),
          FileTime.fromMillis(1_700_000_600_000L));

      Reading<Long> at = ClaudeTranscripts.lastEntryMillis(root, Path.of("/wt/ABC-1-proj"));

      assertThat(at).isEqualTo(new Reading.Read<>(1_700_000_000_000L));
    }

    @Test
    void namesTheNewestLogOfTheSessionAndNoOtherFile(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("session.jsonl"), "{}"),
          FileTime.fromMillis(1_700_000_000_000L));
      Files.setLastModifiedTime(
          Files.writeString(logs.resolve("notes.txt"), "{}"),
          FileTime.fromMillis(1_700_000_600_000L));

      var newest = ClaudeTranscripts.newestLog(root, Path.of("/wt/ABC-1-proj"));

      assertThat(newest).isEqualTo(new Reading.Read<>(logs.resolve("session.jsonl")));
    }

    @Test
    void readsNoSignOfTheSessionFromLogItCannotRead(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.setLastModifiedTime(
          Files.createDirectories(logs.resolve("unreadable.jsonl")),
          FileTime.fromMillis(1_700_000_600_000L));

      Reading<Long> at = ClaudeTranscripts.lastEntryMillis(root, Path.of("/wt/ABC-1-proj"));

      assertThat(at).isEqualTo(new Reading.Read<>(0L));
    }

    @Test
    void suiteRunReadsSessionLogsFromInsideTheBuildNeverFromTheHumansHome() {
      assertThat(ClaudeTranscripts.projectsDir(FakeHost.machine()))
          .startsWithRaw(Path.of("").toAbsolutePath());
    }
  }

  @Nested
  class TypedTextExtraction {
    @Test
    void cutsTheLineJagtTypedOutOfWhatTheHumanWasComposing(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"do itRe-read the file."}}
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"Re-read the file."}}
          """);

      var said =
          ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of("Re-read the file."));

      assertThat(said).isEqualTo(new Reading.Read<>(List.of("do it")));
    }

    @Test
    void quotesTheNewestFiftyPromptsEachCutShortWithTheCountOfOlderOnesFolded(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      String log =
          IntStream.rangeClosed(1, 52)
              .mapToObj(prompt ->
                  "{\"type\":\"user\",\"entrypoint\":\"cli\",\"origin\":{\"kind\":\"human\"},"
                      + "\"message\":{\"content\":\"say "
                      + prompt
                      + (prompt == 52 ? "x".repeat(2_005) : prompt == 51 ? "y".repeat(1_994) : "")
                      + "\"}}")
              .collect(Collectors.joining("\n"));
      Files.writeString(logs.resolve("s.jsonl"), log);

      var said =
          ((Reading.Read<List<String>>)
                  ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of()))
              .value();

      assertThat(said)
          .hasSize(51)
          .contains("say 51" + "y".repeat(1_994))
          .startsWith("2 older of 52 prompts folded", "say 3")
          .last()
          .isEqualTo("say 52" + "x".repeat(1_994) + "… 11 more characters");
    }

    @Test
    void leavesOutWhatHeadlessRunWasPromptedWith(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"sdk-cli","message":{"content":"You stand in for the human"}}
          """);

      var said = ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of());

      assertThat(said).isEqualTo(new Reading.Read<>(List.of()));
    }

    @Test
    void leavesOutWhatWasTypedInFileThatIsNotLog(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("notes.txt"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"do it"}}
          """);

      var said = ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of());

      assertThat(said).isEqualTo(new Reading.Read<>(List.of()));
    }

    @Test
    void readsWhatTheHumanTypedWhereTheCliSplitItIntoTextBlocks(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":[{"type":"text","text":"do "},{"type":"text","text":"it"}]}}
          """);

      var said = ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of());

      assertThat(said).isEqualTo(new Reading.Read<>(List.of("do it")));
    }

    @Test
    void readsWhatTheHumanTypedMidTurnAndNoCommandQueuedByAnotherOrigin(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"fix the login"}}
          {"parentUuid":"p1","isSidechain":false,"attachment":{"type":"queued_command","prompt":"keep the remap","source_uuid":"s1","commandMode":"prompt","origin":{"kind":"human"},"humanTurn":true},"type":"attachment","uuid":"u1","rendered":[{"content":"keep the remap"}],"renderedRole":"system","userType":"external","entrypoint":"cli"}
          {"parentUuid":"p2","isSidechain":false,"attachment":{"type":"queued_command","prompt":"task done","source_uuid":"s2","commandMode":"task-notification","origin":{"kind":"human"}},"type":"attachment","uuid":"u2","entrypoint":"cli"}
          {"parentUuid":"p3","isSidechain":false,"attachment":{"type":"queued_command","prompt":"report of an agent","source_uuid":"s3","commandMode":"prompt","origin":{"kind":"peer","name":"human"}},"type":"attachment","uuid":"u3","entrypoint":"cli"}
          """);

      var said = ClaudeTranscripts.humanSaid(root, Path.of("/wt/ABC-1-proj"), Set.of());

      assertThat(said).isEqualTo(new Reading.Read<>(List.of("fix the login", "keep the remap")));
    }
  }

  @Nested
  class TranscriptTail {
    @Test
    void tailsWhatTheHumanTypedMidTurn(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"assistant","message":{"content":[{"type":"text","text":"Reverting."}]}}
          {"parentUuid":"p1","isSidechain":false,"attachment":{"type":"queued_command","prompt":"keep the remap","source_uuid":"s1","commandMode":"prompt","origin":{"kind":"human"},"humanTurn":true},"type":"attachment","uuid":"u1","rendered":[{"content":"keep the remap"}],"renderedRole":"system","userType":"external","entrypoint":"cli"}
          """);

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of());

      assertThat(tail)
          .isEqualTo(new Reading.Read<>("assistant: Reverting.\nhuman: keep the remap"));
    }

    @Test
    void tailsTheHumansPromptsAndTheModelsTextAndNothingTheToolsSaid(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"fix the login"}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"Looking at it."},{"type":"tool_use","input":{"command":"SECRET-INPUT"}}]}}
          {"type":"user","entrypoint":"cli","message":{"content":[{"type":"tool_result","content":"SECRET-OUTPUT"}]}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"Fixed."}]}}
          """);

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of());

      assertThat(tail)
          .isEqualTo(
              new Reading.Read<>(
                  "human: fix the login\nassistant: Looking at it.\nassistant: Fixed."));
    }

    @Test
    void keepsTheNewestWordsWhenTheTailExceedsItsCap(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"assistant","message":{"content":[{"type":"text","text":"oldest words"}]}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"newest words"}]}}
          """);

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 30, Set.of());

      assertThat(tail).isEqualTo(new Reading.Read<>(" words\nassistant: newest words"));
    }

    @Test
    void readsNoFurtherBackThanItsByteCeilingWhereTheLogIsLarger(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"assistant","message":{"content":[{"type":"text","text":"beyond the ceiling"}]}}
          {"type":"user","entrypoint":"cli","message":{"content":[{"type":"tool_result","content":"%s"}]}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"within the ceiling"}]}}
          """
              .formatted("x".repeat(ConversationTail.TAIL_BYTES)));

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of());

      assertThat(tail).isEqualTo(new Reading.Read<>("assistant: within the ceiling"));
    }

    @Test
    void tailsGoneWhereTheSessionKeepsNoLog(@TempDir Path root) {
      assertThat(ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of()))
          .isEqualTo(new Reading.Gone<>());
    }

    @Test
    @Tag("scenario:principles/a-session-record-that-cannot-be-read")
    void tailsUnreadableWhereTheLogCannotBeRead(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.createDirectories(logs.resolve("session.jsonl"));

      assertThat(ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of()))
          .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    }

    @Test
    void keepsNoEmptyLineWhenTheCapIsFilledExactlyByTheNewestWords(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"assistant","message":{"content":[{"type":"text","text":"aa"}]}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"bb"}]}}
          """);

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 14, Set.of());

      assertThat(tail).isEqualTo(new Reading.Read<>("assistant: bb"));
    }

    @Test
    void tailsNoPromptTheHumanLeftBlank(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"  "}}
          {"type":"assistant","message":{"content":[{"type":"text","text":"Fixed."}]}}
          """);

      var tail = ClaudeTranscripts.tail(root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of());

      assertThat(tail).isEqualTo(new Reading.Read<>("assistant: Fixed."));
    }

    @Test
    void tailsNoLineJagtTypedAsIfTheHumanSaidIt(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("session.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"fix the login"}}
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"Re-read the file."}}
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why red? Re-read the file."}}
          """);

      var tail =
          ClaudeTranscripts.tail(
              root, Path.of("/wt/ABC-1-proj"), 16_000, Set.of("Re-read the file."));

      assertThat(tail).isEqualTo(new Reading.Read<>("human: fix the login\nhuman: why red?"));
    }
  }

  @Nested
  class OpenExchangeAndPrompts {
    @Test
    void readsTheNewestPromptAsTheHumansWhenItIsNotWhatJagtTyped(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"Re-read the file."}}
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          """);

      assertThat(
              ClaudeTranscripts.humanExchangeOpen(
                  root, Path.of("/wt/ABC-1-proj"), Set.of("Re-read the file.")))
          .isEqualTo(new Reading.Read<>(true));
    }

    @Test
    void readsNoOpenExchangeWhenTheAssistantEndedItsTurnAfterTheHumansPrompt(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          {"type":"assistant","message":{"stop_reason":"end_turn","content":[{"type":"text","text":"A typo."}]}}
          """);

      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Read<>(false));
    }

    @Test
    void readsNoOpenExchangeWhenSystemTurnDurationFollowsTheHumansPrompt(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          {"type":"system","subtype":"turn_duration","durationMs":1200}
          """);

      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Read<>(false));
    }

    @Test
    void readsAnOpenExchangeWhileTheAssistantOnlyCallsToolsAfterTheHumansPrompt(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          {"type":"assistant","message":{"stop_reason":"tool_use","content":[{"type":"tool_use","name":"Bash"}]}}
          """);

      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Read<>(true));
    }

    @Test
    void readsAnOpenExchangeWhenToolCallOnlyMentionsEndTurn(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          {"type":"assistant","message":{"stop_reason":"tool_use","content":[{"type":"tool_use","name":"Grep","input":{"pattern":"end_turn"}}]}}
          """);

      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Read<>(true));
    }

    @Test
    void readsTheNewestPromptAsJagtsWhenItIsWhatJagtTypedAfterTheHumansLast(@TempDir Path root)
        throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.writeString(
          logs.resolve("s.jsonl"),
          """
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
          {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"Re-read the file."}}
          """);

      assertThat(
              ClaudeTranscripts.humanExchangeOpen(
                  root, Path.of("/wt/ABC-1-proj"), Set.of("Re-read the file.")))
          .isEqualTo(new Reading.Read<>(false));
    }

    @Test
    @Tag("scenario:principles/a-session-with-no-record")
    void readsNoHumanPromptWhereTheSessionKeptNoRecord(@TempDir Path root) {
      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Gone<>());
    }

    @Test
    @Tag("scenario:principles/a-session-record-that-cannot-be-read")
    void readsNoHumanPromptFromRecordItCannotRead(@TempDir Path root) throws Exception {
      Path logs = Files.createDirectories(root.resolve("-wt-ABC-1-proj"));
      Files.createDirectory(logs.resolve("s.jsonl"));

      assertThat(ClaudeTranscripts.humanExchangeOpen(root, Path.of("/wt/ABC-1-proj"), Set.of()))
          .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    }
  }
}
