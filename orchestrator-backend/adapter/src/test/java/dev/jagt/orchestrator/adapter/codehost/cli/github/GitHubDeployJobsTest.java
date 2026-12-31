package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class GitHubDeployJobsTest {

  private static final String REMOTE = "git@ghe.example.invalid:acme/shop.git";

  private final Processes processes = mock(Processes.class);
  private final GitHubCli github = new GitHubCli(processes, new ReachLedger(), FakeHost.machine());
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void deployJobGreenInTheRunOfTheLaterCommitAheadOfTheShaIsTheAnswer() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                "[{\"databaseId\":9,\"headSha\":\"bbbb222\","
                    + "\"url\":\"https://ghe.example.invalid/acme/shop/actions/runs/9\"}]",
                ""))
        .thenReturn(new Processes.Result(0, "ahead", ""))
        .thenReturn(
            new Processes.Result(
                0,
                "{\"jobs\":[{\"name\":\"build\",\"databaseId\":1,\"conclusion\":\"success\"},"
                    + "{\"name\":\"deploy-prod\",\"databaseId\":42,\"conclusion\":\"success\"}]}",
                ""));

    Answer<DeployJob> answer = github.pipelines().deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.facts())
        .contains(
            new DeployJob(
                new JobName("deploy-prod"),
                42,
                new CommitPipeline(
                    "success", "https://ghe.example.invalid/acme/shop/actions/runs/9"),
                "bbbb222"));
  }

  @Test
  void runOfTheCommitNotAheadOfTheShaIsNotRead() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0, "[{\"databaseId\":9,\"headSha\":\"bbbb222\",\"url\":\"u\"}]", ""))
        .thenReturn(new Processes.Result(0, "behind", ""));

    Answer<DeployJob> answer = github.pipelines().deployJobOn(host, REMOTE, "aaaa111");

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).isEmpty();
  }
}
