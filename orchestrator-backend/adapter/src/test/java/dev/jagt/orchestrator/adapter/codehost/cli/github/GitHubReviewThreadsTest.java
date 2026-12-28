package dev.jagt.orchestrator.adapter.codehost.cli.github;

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
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class GitHubReviewThreadsTest {

  private static final String REQUEST = "https://ghe.corp.invalid/acme/shop/pull/7";

  private final Processes processes = mock(Processes.class);
  private final GitHubCli github = new GitHubCli(processes, new ReachLedger(), FakeHost.machine());
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void requestHoldingMoreThanFiftyPagesOfThreadsIsReadFiftyPagesAndWarnedAsCapped() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                0,
                """
                {"data":{"viewer":{"login":"agent"},"repository":{"pullRequest":{"reviewThreads":{"pageInfo":{"hasNextPage":true,"endCursor":"c"},"nodes":[]}}}}}
                """,
                ""));

    try (FakeLogCapture log = new FakeLogCapture(GitHubReviewThreads.class)) {
      RoundIds round = github.requests().roundIds(host, REQUEST);

      verify(processes, times(50)).run(isNull(), any(Duration.class), anyList());
      assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.CAPPED));
      assertThat(log.events())
          .singleElement()
          .satisfies(event -> assertThat(event.getMessage()).isEqualTo("request threads capped"));
    }
  }

  @Test
  void requestHoldingExactlyFiftyPagesOfThreadsIsReadWholeWithoutWarning() {
    Processes.Result more =
        new Processes.Result(
            0,
            """
            {"data":{"viewer":{"login":"agent"},"repository":{"pullRequest":{"reviewThreads":{"pageInfo":{"hasNextPage":true,"endCursor":"c"},"nodes":[]}}}}}
            """,
            "");
    Processes.Result last =
        new Processes.Result(
            0,
            """
            {"data":{"viewer":{"login":"agent"},"repository":{"pullRequest":{"reviewThreads":{"pageInfo":{"hasNextPage":false,"endCursor":"c"},"nodes":[]}}}}}
            """,
            "");
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(more, Collections.nCopies(48, more).toArray(Processes.Result[]::new))
        .thenReturn(last);

    try (FakeLogCapture log = new FakeLogCapture(GitHubReviewThreads.class)) {
      RoundIds round = github.requests().roundIds(host, REQUEST);

      verify(processes, times(50)).run(isNull(), any(Duration.class), anyList());
      assertThat(round).isInstanceOf(RoundIds.Read.class);
      assertThat(log.events()).isEmpty();
    }
  }
}
