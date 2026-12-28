package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GitLabPipelinesTest {

  private static final String PIPELINE = "https://git.example.invalid/shop/web/-/pipelines/77";
  private static final String SCRIPT_FAILED_JOB =
      "[{\"id\":11,\"name\":\"build\",\"failure_reason\":\"script_failure\"}]";

  private final Processes processes = mock(Processes.class);
  private final PipelineDriver pipelines =
      new GitLabCli(processes, new ReachLedger(), FakeHost.machine()).pipelines();
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void jobThatFailedItsScriptIsInfrastructureWhenItsOwnTraceEndsInGetSources() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, SCRIPT_FAILED_JOB, ""))
        .thenReturn(
            new Processes.Result(
                0,
                "section_start:1700000000:get_sources\r\u001b[0Kfatal: RPC failed; HTTP 500\r\n"
                    + "section_end:1700000001:get_sources\r\u001b[0K"
                    + "ERROR: Job failed: exit code 128\n",
                ""));

    Answer<List<FailedJob>> answer = pipelines.failedJobs(host, PIPELINE);

    assertThat(answer.facts())
        .contains(List.of(new FailedJob("11", "build", "script_failure", true)));
    ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();
    verify(processes, times(2)).run(isNull(), any(Duration.class), command.capture());
    assertThat(command.getAllValues().get(1)).contains("projects/shop%2Fweb/jobs/11/trace");
  }

  @Test
  void jobThatFailedItsScriptStaysOnTheCodeWhenItsTraceEndsInItsScriptStep() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, SCRIPT_FAILED_JOB, ""))
        .thenReturn(
            new Processes.Result(
                0,
                "section_start:1700000000:get_sources\r\u001b[0Kok\n"
                    + "section_end:1700000001:get_sources\r\u001b[0K"
                    + "section_start:1700000002:step_script\r\u001b[0Kmvn verify\n",
                ""));

    Answer<List<FailedJob>> answer = pipelines.failedJobs(host, PIPELINE);

    assertThat(answer.facts())
        .contains(List.of(new FailedJob("11", "build", "script_failure", false)));
  }

  @Test
  void jobThatFailedItsScriptStaysOnTheCodeWhenItsTraceCannotBeRead() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, SCRIPT_FAILED_JOB, ""))
        .thenReturn(new Processes.Result(1, "", "HTTP 500"));

    Answer<List<FailedJob>> answer = pipelines.failedJobs(host, PIPELINE);

    assertThat(answer.facts())
        .contains(List.of(new FailedJob("11", "build", "script_failure", false)));
  }

  @Test
  void jobTheHostGivesAnotherReasonHasNoTraceRead() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"id\":12,\"name\":\"build\",\"failure_reason\":\"job_execution_timeout\"}]",
                ""));

    Answer<List<FailedJob>> answer = pipelines.failedJobs(host, PIPELINE);

    assertThat(answer.facts())
        .contains(List.of(new FailedJob("12", "build", "job_execution_timeout", false)));
    verify(processes, times(1)).run(isNull(), any(Duration.class), anyList());
  }

  @Test
  void jobTheHostCallsInfrastructureHasNoTraceRead() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"id\":9,\"name\":\"unit-tests\","
                    + "\"failure_reason\":\"runner_system_failure\"}]",
                ""));

    pipelines.failedJobs(host, PIPELINE);

    verify(processes, times(1)).run(isNull(), any(Duration.class), anyList());
  }
}
