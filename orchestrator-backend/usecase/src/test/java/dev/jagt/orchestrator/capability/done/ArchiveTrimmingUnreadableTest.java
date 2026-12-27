package dev.jagt.orchestrator.capability.done;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ArchiveTrimmingUnreadableTest {

  @TempDir private Path root;

  private final Reach reach = mock(Reach.class);

  private ArchiveTrimming trimming;

  @BeforeEach
  void trimmingOverAnArchiveOfTwoSnapshots() throws Exception {
    FakeClock clock = new FakeClock();
    clock.advance(Duration.ofDays(5).plusMinutes(15).plusSeconds(30));
    trimming =
        new ArchiveTrimming(
            orchestratorPaths().withRoot(root).build().layout(),
            clock,
            configService().withRoot(root).build(mock(AgentTranscript.class)),
            reach);
  }

  @Test
  void endsTheMarkWhereTheArchiveCannotBeRead() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.createDirectories(root.resolve("archive/261028-101530-ABC-42"));
    Files.write(root.resolve("archive/261028-101530-ABC-42/plan.md"), new byte[700 * 1024]);
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/plan.md"), new byte[700 * 1024]);
    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));
    ArgumentCaptor<BooleanSupplier> stands = ArgumentCaptor.captor();
    verify(reach).marked(any(ReachLost.class), stands.capture());
    Files.move(root.resolve("archive"), root.resolve("moved-away"));

    boolean standing = stands.getValue().getAsBoolean();

    assertThat(standing).isFalse();
  }
}
