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
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class GitLabPipelinesRetryTest {

  private static final String PIPELINE = "https://git.example.invalid/shop/web/-/pipelines/77";

  private final Processes processes = mock(Processes.class);
  private final PipelineDriver pipelines =
      new GitLabCli(processes, new ReachLedger(), FakeHost.machine()).pipelines();
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @ParameterizedTest
  @Tag("scenario:infra-wait/the-dependency-artifacts-expired")
  @CsvSource({
    "refs/merge-requests/42/head,projects/shop%2Fweb/merge_requests/42/pipelines",
    "main,projects/shop%2Fweb/pipelines/77/retry"
  })
  void jobWithExpiredArtifactsIsRetriedByTheEndpointItsRefAllows(String ref, String endpoint) {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"id\":12,\"name\":\"build\",\"ref\":\""
                    + ref
                    + "\",\"failure_reason\":\"missing_dependency_failure\"}]",
                ""));

    pipelines.retryFailed(host, PIPELINE);

    ArgumentCaptor<List<String>> command = ArgumentCaptor.captor();
    verify(processes, times(2)).run(isNull(), any(Duration.class), command.capture());
    assertThat(command.getAllValues().get(1)).containsSubsequence("-X", "POST", endpoint);
  }
}
