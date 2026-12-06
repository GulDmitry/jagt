package dev.jagt.orchestrator.stand;

import static dev.jagt.orchestrator.stand.TestStandStoreBuilder.standStore;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class WorldEventRequestsTest {

  @Test
  void reviewerThreadWaitsWhileNoMergeRequestIsOpen() {
    StandWorld world = mock(StandWorld.class);
    when(world.openRequest()).thenReturn(Optional.empty());

    boolean fired = WorldEvent.reviewerThread("stiff").fire(world);

    assertThat(fired).isFalse();
  }

  @Test
  void reviewerThreadIsAddedToTheOpenMergeRequestAndNoted() {
    StandWorld world = mock(StandWorld.class);
    StandStore store = mock(StandStore.class);
    ReviewThreads threads = mock(ReviewThreads.class);
    when(store.threads()).thenReturn(threads);
    when(world.store()).thenReturn(store);
    when(world.openRequest())
        .thenReturn(Optional.of(JsonMapper.builder().build().readTree("{\"id\":3}")));

    boolean fired = WorldEvent.reviewerThread("stiff").fire(world);

    assertThat(fired).isTrue();
    verify(threads).addThread(3, "greet.sh", 2, "stiff");
    verify(world).note("reviewer thread on merge request 3: stiff");
  }

  @Test
  void anOutsiderCommitWaitsWhileNoMergeRequestIsOpen() {
    StandWorld world = mock(StandWorld.class);
    when(world.openRequest()).thenReturn(Optional.empty());

    boolean fired = WorldEvent.deployBranchCommit("a.txt", "x", "m").fire(world);

    assertThat(fired).isFalse();
  }

  @Test
  void anOutsiderCommitLandsOnTheDeployBranchOfTheOpenMergeRequest() {
    StandWorld world = mock(StandWorld.class);
    StandProject project = mock(StandProject.class);
    Path scratch = Path.of("outsider");
    when(world.openRequest())
        .thenReturn(Optional.of(JsonMapper.builder().build().readTree("{\"id\":3}")));
    when(world.project()).thenReturn(project);
    when(world.scratch("outsider")).thenReturn(scratch);
    DeployBranch deployBranch = mock(DeployBranch.class);
    when(project.deployBranch()).thenReturn(deployBranch);
    when(deployBranch.commit(scratch, "a.txt", "x", "m")).thenReturn("abc123");

    boolean fired = WorldEvent.deployBranchCommit("a.txt", "x", "m").fire(world);

    assertThat(fired).isTrue();
    verify(world).note(org.mockito.ArgumentMatchers.contains("abc123"));
  }

  @Test
  void theHumanTypesNothingBeforeAnyRelay() {
    StandWorld world = mock(StandWorld.class);
    when(world.relaysSeen()).thenReturn(0);

    boolean fired = WorldEvent.humanLine("wait").fire(world);

    assertThat(fired).isFalse();
    verify(world, never()).say(anyString());
  }

  @Test
  void redThenGreenFailsTheRunningPipelineFirstAndFiresNothing(
      @TempDir Path storeDir, @TempDir Path projectRoot) {
    StandStore store = standStore(storeDir).build();
    StandWorld world = new FakeStandWorld(store, StandProject.create(projectRoot));

    boolean fired = WorldEvent.redThenGreen().fire(world);

    assertThat(fired).isFalse();
    assertThat(store.requests().request(1).path("pipeline").asString()).isEqualTo("failed");
  }

  @Test
  void redThenGreenLeavesPipelineThatIsNotRunning(
      @TempDir Path storeDir, @TempDir Path projectRoot) {
    StandStore store = standStore(storeDir).build();
    store.requests().updatePipeline(1, "success");
    StandWorld world = new FakeStandWorld(store, StandProject.create(projectRoot));

    WorldEvent.redThenGreen().fire(world);

    assertThat(store.requests().request(1).path("pipeline").asString()).isEqualTo("success");
  }

  @Test
  void redThenGreenRunsThePipelineAgainOnceTheBranchWasPushed(
      @TempDir Path storeDir, @TempDir Path projectRoot) {
    StandStore store = standStore(storeDir).build();
    StandProject project = StandProject.create(projectRoot);
    StandWorld world = new FakeStandWorld(store, project);
    WorldEvent event = WorldEvent.redThenGreen();
    event.fire(world);
    StandShell.git(project.repo(), "push", "origin", "main:refs/heads/feature");

    boolean fired = event.fire(world);

    assertThat(fired).isTrue();
    assertThat(store.requests().request(1).path("pipeline").asString()).isEqualTo("running");
  }

  @Test
  void redThenGreenWaitsWhileTheBranchWasNotPushed(
      @TempDir Path storeDir, @TempDir Path projectRoot) {
    StandStore store = standStore(storeDir).build();
    StandWorld world = new FakeStandWorld(store, StandProject.create(projectRoot));
    WorldEvent event = WorldEvent.redThenGreen();
    event.fire(world);

    boolean fired = event.fire(world);

    assertThat(fired).isFalse();
    assertThat(store.requests().request(1).path("pipeline").asString()).isEqualTo("failed");
  }
}
