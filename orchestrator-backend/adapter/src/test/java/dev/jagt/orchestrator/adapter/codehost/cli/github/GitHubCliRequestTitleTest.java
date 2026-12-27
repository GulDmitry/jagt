package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class GitHubCliRequestTitleTest {

  private final Processes processes = mock(Processes.class);
  private final GitHubCli github = new GitHubCli(processes, new ReachLedger(), FakeHost.machine());
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();

  @Test
  void titleIsReadFromTheRequestByItsAddressAndStripped() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "Fix the build\n", ""));

    var title = github.requests().requestTitle(host, "https://ghe.corp.invalid/acme/shop/pull/7");

    ArgumentCaptor<List<String>> read = ArgumentCaptor.captor();
    verify(processes).run(isNull(), any(Duration.class), read.capture());
    assertThat(read.getValue())
        .containsSubsequence(
            "pr", "view", "https://ghe.corp.invalid/acme/shop/pull/7", "--json", "title");
    assertThat(title.facts()).contains("Fix the build");
  }
}
