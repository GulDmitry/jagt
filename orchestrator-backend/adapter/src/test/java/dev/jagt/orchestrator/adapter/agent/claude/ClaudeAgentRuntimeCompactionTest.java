package dev.jagt.orchestrator.adapter.agent.claude;

import static dev.jagt.orchestrator.adapter.agent.claude.TestClaudeRuntimeBuilder.claudeRuntime;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.agent.hook.ClaudeSettingsJson;
import dev.jagt.orchestrator.testing.FakeClock;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ClaudeAgentRuntimeCompactionTest {

  @Test
  void compactsTaskSessionLongBeforeItsContextWindowIsFull() {
    String json = ClaudeSettingsJson.settingsJson(null, List.of(), List.of());

    String window =
        new JsonMapper()
            .readTree(json)
            .path("env")
            .path("CLAUDE_CODE_AUTO_COMPACT_WINDOW")
            .asString("");

    assertThat(window).isEqualTo("300000");
  }

  @Test
  void keepsTaskSessionFromWritingTheRepositorysAutoMemory() {
    String json = ClaudeSettingsJson.settingsJson(null, List.of(), List.of());

    boolean enabled = new JsonMapper().readTree(json).path("autoMemoryEnabled").asBoolean(true);

    assertThat(enabled).isFalse();
  }

  @Test
  void keepsAnIdleTaskSessionUncompactedSoColdPromptStillFindsItCold() {
    String json = ClaudeSettingsJson.settingsJson(null, List.of(), List.of());

    boolean idleCompaction = new JsonMapper().readTree(json).path("idleCompaction").asBoolean(true);

    assertThat(idleCompaction).isFalse();
  }

  @Test
  void declaresWhatTheCliSaysAtCompactionUsageLimitAndAnEndThatIsFollowedByStart() {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.words().compactedStart()).isEqualTo("compact");
    assertThat(runtime.words().rateLimitError()).isEqualTo("rate_limit");
    assertThat(runtime.words().continuingEnds()).containsExactlyInAnyOrder("clear", "resume");
  }

  @Test
  void isNotPastTheCacheLifetimeAtTheMomentItsLastActivityExactlyFillsIt() {
    var runtime = claudeRuntime().build(Clock.fixed(Instant.ofEpochMilli(1_000L), ZoneOffset.UTC));

    assertThat(runtime.transcript().pastCacheLifetime(0L, Duration.ofSeconds(1))).isFalse();
    assertThat(runtime.transcript().pastCacheLifetime(0L, Duration.ofMillis(999L))).isTrue();
  }

  @Test
  void expiresItsCacheOnlyWhereTheLifetimeIsPositive() {
    var runtime = claudeRuntime().build(new FakeClock());

    assertThat(runtime.transcript().cacheExpires(Duration.ofHours(1))).isTrue();
    assertThat(runtime.transcript().cacheExpires(Duration.ZERO)).isFalse();
  }
}
