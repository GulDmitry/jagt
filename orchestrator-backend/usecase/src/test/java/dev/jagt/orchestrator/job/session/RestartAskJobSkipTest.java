package dev.jagt.orchestrator.job.session;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.Step;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RestartAskJobSkipTest {

  @TempDir private Path root;

  private RestartAskWorldModel world;

  @BeforeEach
  void restartedJagtWithOneTaskOnItsFirstTurn() {
    world = new RestartAskWorldModel(root);
  }

  @Test
  void asksNothingOfTaskWhoseTurnIsNotTheSessions() {
    world
        .getState()
        .putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotReviveSessionThatIsNotRunning() {
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(false));

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotReviveSessionThatIsNotRunningThoughItsLogWasWrittenWhileJagtWasDown()
      throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(false));
    when(world.getActivity().loggedSince("ABC-42", 1_793_862_000_000L)).thenReturn(true);
    world.restart();

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotTypeOverHumansDraft() {
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().composing("ABC-42")).thenReturn(true);

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void asksNothingOfSessionIdlePastItsCacheLifetime() {
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().cold("ABC-42")).thenReturn(true);

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void asksNothingOfSessionThatWroteNothingWhileJagtWasDown() throws IOException {
    Files.writeString(root.resolve("alive"), "2026-11-05T07:00:00Z");
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().loggedSince("ABC-42", 1_793_862_000_000L)).thenReturn(false);
    world.restart();

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void asksNobodyWhenJagtLeftNoAliveStamp() {
    when(world.getPresence().agentLive("ABC-42")).thenReturn(new Reading.Read<>(true));
    when(world.getActivity().loggedSince(anyString(), anyLong())).thenReturn(true);

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void doesNotAskSessionWhoseWindowCouldNotBeRead() {
    when(world.getPresence().agentLive("ABC-42"))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    world.getJob().runOn(world.getState().tasks());

    verify(world.getRelay(), never())
        .say(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }
}
