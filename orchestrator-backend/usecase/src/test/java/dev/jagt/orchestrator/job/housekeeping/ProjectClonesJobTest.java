package dev.jagt.orchestrator.job.housekeeping;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ProjectClonesJobTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final ProjectCloner cloner = mock(ProjectCloner.class);
  private final Reach reach = mock(Reach.class);
  private final ProjectClonesJob job = new ProjectClonesJob(configService, cloner, reach);

  @TempDir private Path data;

  @Test
  void theJobIsKnownByItsConfigKeyAndDescribed() {
    assertThat(job.id()).isEqualTo("project-clones");
    assertThat(job.describe()).isNotBlank();
  }

  @Test
  void aProjectWithoutAnUrlIsNotCloned() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        projectConfig().withPath(data.resolve("shop").toString()).build())));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.skipped("no project folder is missing"));
    verify(cloner, never()).clone(any(), any());
  }

  @Test
  void aProjectWhoseFolderExistsIsNotCloned() throws IOException {
    Path folder = Files.createDirectory(data.resolve("shop"));
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        projectConfig()
                            .withPath(folder.toString())
                            .withUrl("https://git.example.invalid/shop.git")
                            .build())));

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.skipped("no project folder is missing"));
    verify(cloner, never()).clone(any(), any());
  }

  @Test
  void aClonedProjectIsReachedAndTheRunIsSound() {
    Path folder = data.resolve("shop");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        projectConfig()
                            .withPath(folder.toString())
                            .withUrl("https://git.example.invalid/shop.git")
                            .build())));
    when(cloner.clone("https://git.example.invalid/shop.git", folder)).thenReturn(null);

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    verify(reach).reached("clone", "shop");
    verify(reach, never()).lost(any(), any(BooleanSupplier.class));
  }

  @Test
  void aFailedCloneIsLostWhileItsFolderIsStillMissingAndTheRunFaults() throws IOException {
    Path folder = data.resolve("shop");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        projectConfig()
                            .withPath(folder.toString())
                            .withUrl("https://git.example.invalid/shop.git")
                            .build())));
    when(cloner.clone("https://git.example.invalid/shop.git", folder)).thenReturn("auth failed");

    JobOutcome outcome = job.run();

    ArgumentCaptor<BooleanSupplier> stands = ArgumentCaptor.forClass(BooleanSupplier.class);
    verify(reach)
        .lost(eq(new ReachLost("clone", "shop", List.of(), "auth failed")), stands.capture());
    boolean whileMissing = stands.getValue().getAsBoolean();
    Files.createDirectory(folder);
    boolean onceCloned = stands.getValue().getAsBoolean();
    assertThat(outcome).isEqualTo(JobOutcome.faulted("auth failed"));
    assertThat(whileMissing).isTrue();
    assertThat(onceCloned).isFalse();
    verify(reach, never()).reached("clone", "shop");
  }

  @Test
  void theJobIsCloningWhileItsCloneRuns() {
    Path folder = data.resolve("shop");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "shop",
                        projectConfig()
                            .withPath(folder.toString())
                            .withUrl("https://git.example.invalid/shop.git")
                            .build())));
    when(cloner.clone("https://git.example.invalid/shop.git", folder))
        .thenAnswer(_ -> job.cloning() ? null : "not cloning");

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.ran());
    assertThat(job.cloning()).isFalse();
  }
}
