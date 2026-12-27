package dev.jagt.orchestrator.capability.done;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ArchiveTrimmingTest {

  @TempDir private Path root;

  private final Reach reach = mock(Reach.class);
  private ArchiveTrimming trimming;

  @BeforeEach
  void trimmingOverArchiveHoldingOneSnapshotPerTask() throws Exception {
    ConfigService config = configService().withRoot(root).build(mock(AgentTranscript.class));
    FakeClock clock = new FakeClock();
    clock.advance(Duration.ofDays(5).plusMinutes(15).plusSeconds(30));
    trimming =
        new ArchiveTrimming(
            orchestratorPaths().withRoot(root).build().layout(), clock, config, reach);
    Files.createDirectories(root.resolve("archive/261028-101530-ABC-42"));
    Files.write(root.resolve("archive/261028-101530-ABC-42/plan.md"), new byte[700 * 1024]);
  }

  @Test
  void keepsSnapshotYoungerThanRetentionPastTheByteBudgetAndMarksTheHead() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/plan.md"), new byte[700 * 1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    assertThat(root.resolve("archive/261020-000000-ABC-1/plan.md")).exists();
    verify(reach).marked(any(ReachLost.class), any(BooleanSupplier.class));
  }

  @Test
  void dropsSnapshotPastRetentionOncePastTheByteBudget() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.createDirectories(root.resolve("archive/260801-000000-ABC-1"));
    Files.write(root.resolve("archive/260801-000000-ABC-1/plan.md"), new byte[700 * 1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    assertThat(root.resolve("archive/260801-000000-ABC-1")).doesNotExist();
    verify(reach, never()).marked(any(ReachLost.class), any(BooleanSupplier.class));
  }

  @Test
  void dropsYoungSnapshotAsBeforeWhenNoRetentionIsSet() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 1\n");
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/plan.md"), new byte[700 * 1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    assertThat(root.resolve("archive/261020-000000-ABC-1")).doesNotExist();
  }

  @Test
  void keepsSnapshotExactlyAtTheEdgeOfItsRetention() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 8\n");
    Files.createDirectories(root.resolve("archive/261020-101531-ABC-1"));
    Files.write(root.resolve("archive/261020-101531-ABC-1/plan.md"), new byte[700 * 1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    assertThat(root.resolve("archive/261020-101531-ABC-1/plan.md")).exists();
  }

  @Test
  void keepsEverySnapshotWhenTheFilesHoldExactlyTheBudgetWhateverTheirFoldersWeigh()
      throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 1\n");
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1/notes"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/notes/plan.md"), new byte[331_776]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    assertThat(root.resolve("archive/261020-000000-ABC-1/notes/plan.md")).exists();
  }

  @Test
  void marksNothingWhenTheBudgetIsMetExactlyAndTheRetainedSnapshotStands() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/plan.md"), new byte[331_776]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    verify(reach, never()).marked(any(ReachLost.class), any(BooleanSupplier.class));
  }

  @Test
  void marksNothingWhenOnlyTheNewestSnapshotHoldsTheStorePastTheBudget() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.write(root.resolve("archive/261028-101530-ABC-42/plan.md"), new byte[2048 * 1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    verify(reach, never()).marked(any(ReachLost.class), any(BooleanSupplier.class));
  }

  @Test
  void marksNothingWithoutRetentionWhenTheStoreStaysPastTheBudget() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 1\n");
    Files.write(root.resolve("archive/261028-101530-ABC-42/plan.md"), new byte[2048 * 1024]);
    Files.createDirectories(root.resolve("archive/261029-000000-ABC-2"));
    Files.write(root.resolve("archive/261029-000000-ABC-2/plan.md"), new byte[1024]);

    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));

    verify(reach, never()).marked(any(ReachLost.class), any(BooleanSupplier.class));
  }

  @Test
  void endsTheMarkOnceTheBudgetIsRaisedAboveWhatRetentionHolds() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 1\n    retentionDays: 30\n");
    Files.createDirectories(root.resolve("archive/261020-000000-ABC-1"));
    Files.write(root.resolve("archive/261020-000000-ABC-1/plan.md"), new byte[700 * 1024]);
    trimming.trim(root.resolve("archive/261028-101530-ABC-42"));
    ArgumentCaptor<BooleanSupplier> stands = ArgumentCaptor.forClass(BooleanSupplier.class);
    verify(reach).marked(any(ReachLost.class), stands.capture());
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  archive:\n    maxMegabytes: 50\n    retentionDays: 30\n");

    boolean standing = stands.getValue().getAsBoolean();

    assertThat(standing).isFalse();
  }
}
