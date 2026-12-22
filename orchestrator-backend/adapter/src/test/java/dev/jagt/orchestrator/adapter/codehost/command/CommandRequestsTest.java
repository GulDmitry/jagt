package dev.jagt.orchestrator.adapter.codehost.command;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CommandRequestsTest {

  private static final String REQUEST = "https://ci.example.invalid/requests/9";

  private final Processes processes = mock(Processes.class);
  private final CommandPipeline command = new CommandPipeline(processes, new ReachLedger());
  private final HostSettings noting =
      hostSettings()
          .withKey("orchestrator.projects.shop.codeHost")
          .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
          .withNotesCommand(List.of("/bin/ci-notes", "{request}"))
          .build();

  @Test
  void aRoundIsTheNoteIdsTheCommandPrintsWithNoHeadAndNoJob() {
    when(processes.run(any(Path.class), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(0, "n-7\n\n n-9 \n", ""));

    RoundIds round = command.requests().roundIds(noting, REQUEST);

    assertThat(round)
        .isEqualTo(
            new RoundIds.Read(
                List.of(
                    new RoundIds.OpenThread(new HostId("n-7"), new HostId("n-7")),
                    new RoundIds.OpenThread(new HostId("n-9"), new HostId("n-9"))),
                Optional.empty(),
                List.of()));
  }

  @Test
  void aRoundIsUnreadWhereTheNotesCommandFails() {
    when(processes.run(any(Path.class), any(Duration.class), anyList()))
        .thenReturn(new Processes.Result(2, "", "rate limited"));

    RoundIds round = command.requests().roundIds(noting, REQUEST);

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.FAILED));
  }

  @Test
  void roundOfNoNotesCommandIsUnreadNotWholeRoundNamingNothing() {
    HostSettings silent =
        hostSettings().withPipelineCommand(List.of("/bin/ci-state", "{sha}")).build();

    RoundIds round = command.requests().roundIds(silent, REQUEST);

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.UNPARSED));
  }
}
