package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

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

class GitLabCliRequestTitleTest {

  private final Processes processes = mock(Processes.class);
  private final HostSettings host = hostSettings().withRepository(Path.of("/repo")).build();
  private final GitLabCli gitlab = new GitLabCli(processes, new ReachLedger(), FakeHost.machine());

  @Test
  void titleIsReadFromTheRecordOfTheRequestByItsNumber() {
    when(processes.run(isNull(), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "{\"title\":\"Fix the build\"}", ""));

    var title =
        gitlab
            .requests()
            .requestTitle(host, "https://git.example.invalid/shop/web/-/merge_requests/8");

    ArgumentCaptor<List<String>> read = ArgumentCaptor.captor();
    verify(processes).run(isNull(), any(Duration.class), read.capture());
    assertThat(read.getValue()).contains("projects/shop%2Fweb/merge_requests/8");
    assertThat(title.facts()).contains("Fix the build");
  }
}
