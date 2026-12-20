package dev.jagt.orchestrator.adapter.codehost.offline;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class NoCodeHostTest {

  private final NoCodeHost none = new NoCodeHost();
  private final HostSettings host =
      new HostSettings(
          "shop",
          "orchestrator.codeHost",
          Path.of("/repo"),
          dev.jagt.orchestrator.task.repo.ProjectConfig.CodeHost.defaults());

  @Test
  void noPipelineIsReadAndTheDeploySettlesOnTheAddressNoHostHas() {
    Answer<CommitPipeline> answer =
        none.pipelines().onCommit(host, "git@git.example.invalid:shop/web.git", "0123abc");

    assertThat(answer.facts().orElseThrow().hosted()).isFalse();
  }

  @Test
  void noPipelineIsReadOnBranch() {
    Answer<CommitPipeline> answer =
        none.pipelines()
            .onBranchSince(host, "git@git.example.invalid:shop/web.git", "dev", "0123abc");

    assertThat(answer.facts()).contains(new CommitPipeline("none", ""));
  }

  @Test
  void nothingIsReRun() {
    assertThat(
            none.pipelines()
                .retryFailed(host, "https://git.example.invalid/shop/web/-/pipelines/7")
                .facts())
        .isEmpty();
  }

  @Test
  void noRequestIsClosed() {
    assertThat(
            none.requests()
                .closeRequest(host, "https://git.example.invalid/shop/web/-/merge_requests/7")
                .facts())
        .isEmpty();
  }

  @Test
  void noNoteIsAwaitingAnAnswer() {
    assertThat(
            none.requests()
                .openThreads(host, "https://git.example.invalid/shop/web/-/merge_requests/7")
                .facts())
        .contains(OpenThreads.NONE);
  }

  @Test
  void noNoteIsResolved() {
    assertThat(
            none.requests()
                .resolvedNotes(host, "https://git.example.invalid/shop/web/-/merge_requests/7")
                .facts())
        .contains(List.of());
  }

  @Test
  void noRequestIsOpenedAndNothingFailed() {
    Answer<String> answer =
        none.requests()
            .openRequest(
                host,
                "git@git.example.invalid:shop/web.git",
                new RequestDraft("b", "main", "t", "d"));

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEmpty();
  }
}
