package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class GitLabPipelinesDeployJobTest {

  private static final String REMOTE = "git@git.example.invalid:shop/web.git";

  private final Processes processes = mock(Processes.class);
  private final PipelineDriver pipelines =
      new GitLabCli(processes, new ReachLedger(), FakeHost.machine()).pipelines();
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void deployJobGreenInTheChildPipelineOfTheLaterCommitHoldingTheShaIsTheAnswer() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[{\"id\":5,\"sha\":\"aaaa111\"}]", ""))
        .thenReturn(new Processes.Result(0, "[{\"id\":9,\"sha\":\"bbbb222\"}]", ""))
        .thenReturn(
            new Processes.Result(0, "[{\"id\":1,\"name\":\"build\",\"status\":\"success\"}]", ""))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "{\"id\":\"aaaa111\"}", ""))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"name\":\"trigger\",\"status\":\"success\","
                    + "\"downstream_pipeline\":{\"id\":31,\"project_id\":8}}]",
                ""))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"id\":42,\"name\":\"deploy-prod\",\"status\":\"success\","
                    + "\"pipeline\":{\"web_url\":\"https://git.example.invalid/shop/web/-/pipelines/31\"}}]",
                ""));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.facts())
        .contains(
            new DeployJob(
                new JobName("deploy-prod"),
                42,
                new CommitPipeline(
                    "success", "https://git.example.invalid/shop/web/-/pipelines/31"),
                "bbbb222"));
  }

  @Test
  void bridgeStartingNoChildPipelineIsNeverReadAsOne() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "[{\"id\":7,\"sha\":\"aaaa1119\"}]", ""))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "[{\"name\":\"notify\",\"status\":\"success\"}]", ""));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.failure()).isEmpty();
    verify(processes, times(4)).run(isNull(), any(Duration.class), anyList());
  }

  @Test
  void pipelineOfTheCommitNotHoldingTheShaIsNotRead() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "[{\"id\":9,\"sha\":\"bbbb222\"}]", ""))
        .thenReturn(new Processes.Result(0, "{\"id\":\"cccc333\"}", ""))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"id\":42,\"name\":\"deploy-prod\",\"status\":\"success\","
                    + "\"pipeline\":{\"web_url\":\"https://git.example.invalid/shop/web/-/pipelines/9\"}}]",
                ""));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEmpty();
  }

  @Test
  void hostThatCannotListPipelinesIsFailureNamingItsOutput() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "<html>", ""));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.failure()).isEqualTo("glab gave output that is not JSON");
  }

  @Test
  void childPipelinesAreFollowedThreeLevelsDeepAtMost() {
    doReturn(new Processes.Result(0, "[]", ""))
        .when(processes)
        .run(isNull(), any(Duration.class), anyList());
    doReturn(new Processes.Result(0, "[{\"id\":5,\"sha\":\"aaaa111\"}]", ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat((List<String> command) -> command.toString().contains("pipelines?sha=")));
    doReturn(
            new Processes.Result(
                0,
                "[{\"name\":\"trigger\",\"status\":\"success\","
                    + "\"downstream_pipeline\":{\"id\":31,\"project_id\":8}}]",
                ""))
        .when(processes)
        .run(
            isNull(),
            any(Duration.class),
            argThat((List<String> command) -> command.toString().contains("/bridges")));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.facts()).isEmpty();
    verify(processes, times(3))
        .run(
            isNull(),
            any(Duration.class),
            argThat((List<String> command) -> command.toString().contains("/bridges")));
  }

  @Test
  void childPipelineThatCannotBeReadIsFailureNotAnEmptyAnswer() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "[{\"id\":5,\"sha\":\"aaaa111\"}]", ""))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(new Processes.Result(0, "[]", ""))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"name\":\"trigger\",\"status\":\"success\","
                    + "\"downstream_pipeline\":{\"id\":31,\"project_id\":8}}]",
                ""))
        .thenReturn(new Processes.Result(0, "<html>", ""));

    Answer<DeployJob> answer = pipelines.deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.failure()).isEqualTo("glab gave output that is not JSON");
  }
}
