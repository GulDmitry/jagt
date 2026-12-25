package dev.jagt.orchestrator.adapter.codehost.offline;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReplayCodeHostTest {

  private final ReplayCodeHost replay = new ReplayCodeHost();
  private final HostSettings host =
      new HostSettings(
          "proj",
          "orchestrator.codeHost",
          Path.of("/repo"),
          dev.jagt.orchestrator.task.repo.ProjectConfig.CodeHost.defaults());

  @Test
  void replayedFailureReadsAsTheCodesSoTheSessionHearsOfIt() {
    Answer<List<FailedJob>> answer =
        replay.pipelines().failedJobs(host, "https://git.example.invalid/shop/web/-/pipelines/77");

    assertThat(answer.facts()).contains(List.of());
  }

  @Test
  void replayedRunSendsNothingToHost() {
    Answer<String> answer =
        replay.pipelines().retryFailed(host, "https://git.example.invalid/shop/web/-/pipelines/77");

    assertThat(answer.facts()).isEmpty();
  }

  @Test
  void replayedRunReadsEveryCommitAsGreenSoItsDeploysAreChecked() {
    assertThat(
            replay
                .pipelines()
                .onCommit(host, "/tmp/shop.git", "0123abc")
                .facts()
                .orElseThrow()
                .status())
        .isEqualTo("success");
  }

  @Test
  void replayedRunClosesNoRequest() {
    assertThat(
            replay
                .requests()
                .closeRequest(host, "https://git.example.invalid/shop/web/-/merge_requests/7")
                .facts())
        .isEmpty();
  }

  @Test
  void noRequestIsOpenedAndNothingFailed() {
    Answer<String> answer =
        replay
            .requests()
            .openRequest(
                host,
                "git@git.example.invalid:shop/web.git",
                new RequestDraft("b", "main", "t", "d"));

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEmpty();
  }

  @Test
  @Tag("scenario:review/a-replayed-request-is-swept")
  void replayedRequestRoundIsReadSoTheSweepNeverAsksTheMasterOfAnUnreadHost() {
    RoundIds round = replay.requests().roundIds(host, "http://127.0.0.1:8080/requests/1");

    assertThat(round).isInstanceOf(RoundIds.Read.class);
  }
}
