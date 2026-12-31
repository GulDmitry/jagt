package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GitLabPipelineRepliesTraceTest {

  @ParameterizedTest
  @ValueSource(strings = {"get_sources", "prepare_executor", "prepare_script", "restore_cache"})
  void jobEndedBeforeItsScriptStepWhenItOpenedOnlySectionsBeforeIt(String section) {
    String trace =
        "section_start:1700000000:"
            + section
            + "\r\u001b[0Kfatal: RPC failed; HTTP 500\r\n"
            + "section_end:1700000001:"
            + section
            + "\r\u001b[0KERROR: Job failed: exit code 128\n";

    assertThat(GitLabPipelineReplies.endedBeforeScript(trace)).isTrue();
  }

  @Test
  void jobDidNotEndBeforeItsScriptStepWhenItOpenedThatStep() {
    String trace =
        "section_start:1700000000:get_sources\r\u001b[0Kok\n"
            + "section_end:1700000001:get_sources\r\u001b[0K"
            + "section_start:1700000002:step_script\r\u001b[0Kmvn verify\n"
            + "ERROR: Job failed: exit code 1\n";

    assertThat(GitLabPipelineReplies.endedBeforeScript(trace)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "ERROR: Job failed: exit code 1\n",
        "section_start:1700000000:after_script\r\n"
      })
  void jobDidNotEndBeforeItsScriptStepWhenItOpenedNoSectionBeforeIt(String trace) {
    assertThat(GitLabPipelineReplies.endedBeforeScript(trace)).isFalse();
  }
}
