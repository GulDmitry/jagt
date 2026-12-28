package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeAgentRuntimeResumeTest {

  @Test
  void readsTheConversationSessionLogAndActivityOfWorktreeFromWhereTheCliKeepsThem(
      @TempDir Path worktree) throws Exception {
    Path logs =
        Files.createDirectories(
            ClaudeTranscripts.projectsDir(FakeHost.machine())
                .resolve(ClaudeTranscripts.slug(worktree)));
    Path log =
        Files.writeString(
            logs.resolve("s.jsonl"),
            """
            {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"fix the login"}}
            """);
    Files.setLastModifiedTime(log, java.nio.file.attribute.FileTime.fromMillis(1_700_000_000_000L));
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().conversationTail(worktree, 16_000, Set.of()))
        .isEqualTo(new Reading.Read<>("human: fix the login"));
    assertThat(runtime.transcript().sessionLogOf(worktree)).isEqualTo(new Reading.Read<>(log));
    assertThat(runtime.transcript().lastSessionActivity(worktree))
        .isEqualTo(new Reading.Read<>(1_700_000_000_000L));
    assertThat(runtime.transcript().humanSaid(worktree, Set.of()))
        .isEqualTo(new Reading.Read<>(List.of("fix the login")));
  }

  @Test
  void readsTheContextOfTheLastCallOfWorktreesSessionLog(@TempDir Path worktree) throws Exception {
    Path logs =
        Files.createDirectories(
            ClaudeTranscripts.projectsDir(FakeHost.machine())
                .resolve(ClaudeTranscripts.slug(worktree)));
    Files.writeString(
        logs.resolve("s.jsonl"),
        """
        {"type":"assistant","message":{"id":"m1","usage":{"input_tokens":2,"cache_read_input_tokens":4000}}}
        """);
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().lastContextTokens(worktree))
        .isEqualTo(new Reading.Read<>(4_002L));
  }

  @Test
  void readsContextOfTheNamedLogWhateverIsNewestInTheWorktree(@TempDir Path logs) throws Exception {
    Path named = logs.resolve("named.jsonl");
    Files.writeString(
        named,
        """
        {"type":"assistant","message":{"id":"m1","usage":{"input_tokens":3,"cache_read_input_tokens":500}}}
        """);
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().contextTokensOf(named)).isEqualTo(new Reading.Read<>(503L));
  }

  @Test
  void readsNoContextWhereWorktreeHasNoSessionLog(@TempDir Path worktree) {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().lastContextTokens(worktree)).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void datesNoActivityAsZeroWhereWorktreeHasNoSessionDirectory(@TempDir Path worktree) {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().lastSessionActivity(worktree))
        .isEqualTo(new Reading.Read<>(0L));
  }

  @Test
  void readsTheHumansQuestionAsTheNewestPromptOfWorktree(@TempDir Path worktree) throws Exception {
    Path logs =
        Files.createDirectories(
            ClaudeTranscripts.projectsDir(FakeHost.machine())
                .resolve(ClaudeTranscripts.slug(worktree)));
    Files.writeString(
        logs.resolve("s.jsonl"),
        """
        {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"why is it red?"}}
        """);
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().humanExchangeOpen(worktree, Set.of("Re-read the file.")))
        .isEqualTo(new Reading.Read<>(true));
  }

  @Test
  void readsLineJagtTypedAsNoHumanPromptOfWorktree(@TempDir Path worktree) throws Exception {
    Path logs =
        Files.createDirectories(
            ClaudeTranscripts.projectsDir(FakeHost.machine())
                .resolve(ClaudeTranscripts.slug(worktree)));
    Files.writeString(
        logs.resolve("s.jsonl"),
        """
        {"type":"user","entrypoint":"cli","origin":{"kind":"human"},"message":{"content":"Re-read the file."}}
        """);
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().humanExchangeOpen(worktree, Set.of("Re-read the file.")))
        .isEqualTo(new Reading.Read<>(false));
  }
}
