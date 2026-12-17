package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessionTextsTest {

  @Test
  void namesTheErrorWordThatMeansUsageLimit() {
    assertThat(SessionTexts.rateLimitError("claude")).isEqualTo("rate_limit");
  }

  @Test
  void namesTheEndReasonsNewStartFollowsAtOnce() {
    assertThat(SessionTexts.continuingEnds("claude")).containsExactlyInAnyOrder("clear", "resume");
  }

  @Test
  void namesTheStartThatFollowsCompaction() {
    assertThat(SessionTexts.compactedStart("claude")).isEqualTo("compact");
  }

  @Test
  void saysNothingForRuntimeThatShipsNoHooks() {
    assertThat(SessionTexts.rateLimitError("a-cli-that-ships-no-hooks")).isEmpty();
    assertThat(SessionTexts.continuingEnds("a-cli-that-ships-no-hooks")).isEmpty();
    assertThat(SessionTexts.compactedStart("a-cli-that-ships-no-hooks")).isEmpty();
  }

  @Test
  void declaresNoTrustDialogPhraseForRuntimeThatShipsNoHooks() {
    assertThat(SessionTexts.trustDialog("a-cli-that-ships-no-hooks")).isEmpty();
  }
}
