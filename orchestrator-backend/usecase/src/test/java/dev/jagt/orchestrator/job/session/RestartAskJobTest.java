package dev.jagt.orchestrator.job.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.Step;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RestartAskJobTest {

  @TempDir private Path root;

  private RestartAskWorldModel world;

  @BeforeEach
  void restartedJagtWithOneTaskOnItsFirstTurn() {
    world = new RestartAskWorldModel(root);
  }

  @Test
  void asksRunningSessionHoldingAnOpenTurnToRepeatItsReport() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    world.getTurns().opened("ABC-42", "round-not-ready", "digest", TaskStatus.REVIEW_PENDING);
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().loggedSince("ABC-42", 1_793_862_000_000L)).thenReturn(true);
    world.restart();

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay())
        .say(
            "ABC-42",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(world.getState().task("ABC-42").orElseThrow()));
  }

  @Test
  void keepsAskingTheOtherTasksWhenOneCannotBeTold() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    world
        .getState()
        .putTask("ABC-43", TaskStateBuilder.of("proj", "/wt2", TaskStatus.IN_PROGRESS).build());
    world.getTurns().opened("ABC-43", "start", "digest", TaskStatus.IN_PROGRESS);
    when(world.getPresence().agentLive(anyString())).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().loggedSince(anyString(), eq(1_793_862_000_000L))).thenReturn(true);
    world.restart();
    doThrow(new PortFailure("No session"))
        .when(world.getRelay())
        .say(
            "ABC-42",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(world.getState().task("ABC-42").orElseThrow()));

    JobOutcome outcome = world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay())
        .say(
            "ABC-43",
            Step.RESTARTED,
            "jagt was restarted.",
            SessionStanding.of(world.getState().task("ABC-43").orElseThrow()));
    assertThat(outcome).isEqualTo(JobOutcome.faulted("No session"));
  }

  @Test
  void runsOnceAfterTheStartAndNotOnAnInterval() {
    assertThat(world.getJob().every()).isNull();
  }
}
