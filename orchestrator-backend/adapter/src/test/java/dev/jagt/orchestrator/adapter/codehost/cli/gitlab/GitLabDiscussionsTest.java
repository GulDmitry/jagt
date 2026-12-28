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

class GitLabDiscussionsTest {

  private static final String REQUEST = "https://git.example.invalid/shop/web/-/merge_requests/9";
  private static final String QUIET = "{\"notes\":[{\"id\":1,\"resolvable\":false}]}";
  private static final String FULL_PAGE = "[" + (QUIET + ",").repeat(99) + QUIET + "]";

  private final Processes processes = mock(Processes.class);
  private final GitLabCli gitlab = new GitLabCli(processes, new ReachLedger(), FakeHost.machine());
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void requestHoldingMoreThanFiftyFullPagesOfDiscussionsIsReadFiftyPagesAndWarnedAsCapped() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "{\"username\":\"agent\"}", ""))
        .thenReturn(new Processes.Result(0, "{}", ""))
        .thenReturn(new Processes.Result(0, FULL_PAGE, ""));

    try (FakeLogCapture log = new FakeLogCapture(GitLabDiscussions.class)) {
      RoundIds round = gitlab.requests().roundIds(host, REQUEST);

      verify(processes, times(52)).run(isNull(), any(Duration.class), anyList());
      assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.CAPPED));
      assertThat(log.events())
          .singleElement()
          .satisfies(
              event -> assertThat(event.getMessage()).isEqualTo("request discussions capped"));
    }
  }

  @Test
  void requestHoldingFortyNineFullPagesAndOneShortPageIsReadWholeWithoutWarning() {
    Processes.Result page = new Processes.Result(0, FULL_PAGE, "");
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(0, "{\"username\":\"agent\"}", ""),
            new Processes.Result(0, "{}", ""))
        .thenReturn(page, Collections.nCopies(48, page).toArray(Processes.Result[]::new))
        .thenReturn(new Processes.Result(0, "[" + QUIET + "]", ""));

    try (FakeLogCapture log = new FakeLogCapture(GitLabDiscussions.class)) {
      RoundIds round = gitlab.requests().roundIds(host, REQUEST);

      verify(processes, times(52)).run(isNull(), any(Duration.class), anyList());
      assertThat(round).isInstanceOf(RoundIds.Read.class);
      assertThat(log.events()).isEmpty();
    }
  }
}
