package dev.jagt.orchestrator.task.usage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AssistantCallKindTest {

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"COMMAND_MAP", "BRANCH_NAME"})
  void readsNoToolForKindsAnsweredFromTheirPromptAlone(AssistantCallKind kind) {
    assertThat(kind.readsTools()).isFalse();
  }

  @Test
  void asksOnlyTheMasterReviewToAnswerNowAfterTwelveCalls() {
    assertThat(AssistantCallKind.MASTER_REVIEW.answerNowAfterCalls()).hasValue(12);
    assertThat(AssistantCallKind.MASTER_PLAN.answerNowAfterCalls()).isEmpty();
  }

  @ParameterizedTest
  @EnumSource(
      value = AssistantCallKind.class,
      names = {"TRACKER_WRITE", "CHANNEL_DELIVERY"},
      mode = EnumSource.Mode.EXCLUDE)
  void asksAgainWhenTheAnswerOfKindsThatOnlyReadCannotBeRead(AssistantCallKind kind) {
    assertThat(kind.repeatsUnreadAnswer()).isTrue();
  }

  @Test
  void neverAsksTheChannelDeliveryAgainBecauseTheFirstPostMayHaveLanded() {
    assertThat(AssistantCallKind.CHANNEL_DELIVERY.repeatsUnreadAnswer()).isFalse();
  }

  @Test
  void neverAsksTheTrackerWriteAgainBecauseTheFirstWriteMayHaveLanded() {
    assertThat(AssistantCallKind.TRACKER_WRITE.repeatsUnreadAnswer()).isFalse();
    assertThat(AssistantCallKind.TRACKER_WRITE.readsTools()).isTrue();
  }

  @Test
  void readsToolsForTicketRead() {
    assertThat(AssistantCallKind.TICKET_READ.readsTools()).isTrue();
  }

  @Test
  void sumsOnlyTheMasterKindsIntoMasterSpend() {
    Map<AssistantCallKind, TokenUsage> byKind =
        Map.of(
            AssistantCallKind.MASTER_REVIEW, TokenUsage.ofCall(100, 0, 10, 0.10),
            AssistantCallKind.MASTER_PLAN, TokenUsage.ofCall(200, 0, 20, 0.20),
            AssistantCallKind.MASTER_ANSWER, TokenUsage.ofCall(300, 0, 30, 0.30),
            AssistantCallKind.MASTER_STOP, TokenUsage.ofCall(400, 0, 40, 0.40),
            AssistantCallKind.STOP_TRIAGE, TokenUsage.ofCall(500, 0, 50, 0.50));

    TokenUsage spent = AssistantCallKind.masterSpend(byKind);

    assertThat(spent.calls()).isEqualTo(4);
    assertThat(spent.costUsd()).isCloseTo(1.0, within(0.0001));
  }
}
