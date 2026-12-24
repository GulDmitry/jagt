package dev.jagt.orchestrator.job.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Intake;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IntakePauseTest {

  private final StateService stateService = mock(StateService.class);
  private final HandBack handBack = mock(HandBack.class);
  private final IntakeHistory history = mock(IntakeHistory.class);
  private final IntakePause pause =
      new IntakePause(
          stateService,
          new NextMove(handBack, new FlowRules(new TaskChart(Composition.builtIn()))),
          history);

  @Test
  void holdsAndReportsThePauseWhileAsManyTasksAreYoursAsTheCap() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("api", "/wt/ABC-1", TaskStatus.PLAN_PENDING).build());
    tasks.put("ABC-2", TaskStateBuilder.of("api", "/wt/ABC-2", TaskStatus.PLAN_PENDING).build());
    tasks.put("ABC-3", TaskStateBuilder.of("api", "/wt/ABC-3", TaskStatus.PLAN_PENDING).build());
    tasks.put("ABC-4", TaskStateBuilder.of("api", "/wt/ABC-4", TaskStatus.IN_PROGRESS).build());
    when(stateService.tasks()).thenReturn(tasks);
    when(handBack.round(any())).thenReturn(RoundState.NONE);
    TrackerConfig tracker =
        new TrackerConfig(
            "take",
            "jira",
            "jdoe",
            "Ready",
            null,
            null,
            null,
            null,
            null,
            new Intake(3),
            null,
            null,
            null);

    boolean held = pause.holds(tracker);

    assertThat(held).isTrue();
    verify(history).pauseOn(3, 3);
  }

  @Test
  void releasesAndEndsThePauseWhenFewerTasksAreYoursThanTheCap() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("api", "/wt/ABC-1", TaskStatus.PLAN_PENDING).build());
    tasks.put("ABC-2", TaskStateBuilder.of("api", "/wt/ABC-2", TaskStatus.IN_PROGRESS).build());
    when(stateService.tasks()).thenReturn(tasks);
    when(handBack.round(any())).thenReturn(RoundState.NONE);
    TrackerConfig tracker =
        new TrackerConfig(
            "take",
            "jira",
            "jdoe",
            "Ready",
            null,
            null,
            null,
            null,
            null,
            new Intake(2),
            null,
            null,
            null);

    boolean held = pause.holds(tracker);

    assertThat(held).isFalse();
    verify(history).pauseOff();
    verify(history, never()).pauseOn(anyLong(), anyInt());
  }

  @Test
  void neverHoldsWhileTheCapIsUnset() {
    Map<String, TaskState> tasks = new LinkedHashMap<>();
    tasks.put("ABC-1", TaskStateBuilder.of("api", "/wt/ABC-1", TaskStatus.PLAN_PENDING).build());
    when(stateService.tasks()).thenReturn(tasks);
    when(handBack.round(any())).thenReturn(RoundState.NONE);

    boolean held = pause.holds(TrackerConfig.defaults());

    assertThat(held).isFalse();
    verify(history, never()).pauseOn(anyLong(), anyInt());
  }
}
