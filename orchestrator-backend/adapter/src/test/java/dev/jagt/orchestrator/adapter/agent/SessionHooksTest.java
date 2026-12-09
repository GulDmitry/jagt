package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessionHooksTest {

  @Test
  void mapsNothingForRuntimeThatDeclaresNoEvents() {
    assertThat(SessionHooks.of("a-cli-that-ships-no-hooks")).isEmpty();
  }

  @Test
  void declaresTheEventPermissionPromptOpensOnWithoutMappingItToState() {
    assertThat(SessionHooks.permissionRequest("claude")).contains("PermissionRequest");
    assertThat(SessionHooks.of("claude")).doesNotContainKey("PermissionRequest");
  }

  @Test
  void declaresOnlyStatesTheOrchestratorAnswersTo() {
    assertThat(SessionHooks.of("claude").values()).isSubsetOf("waiting", "gone", "idle", "working");
  }

  @Test
  void declaresTheEventPromptIsAnsweredOnWithoutMappingItToState() {
    assertThat(SessionHooks.promptGate("claude")).contains("UserPromptSubmit");
    assertThat(SessionHooks.of("claude")).doesNotContainKey("UserPromptSubmit");
  }
}
