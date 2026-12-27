package dev.jagt.orchestrator.job.tracker.event;

import static dev.jagt.orchestrator.job.tracker.TestTrackerConfigBuilder.trackerConfig;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Event;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite.Mode;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TrackerEventWatchTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final TrackerWorkflow workflow = mock(TrackerWorkflow.class);
  private final TrackerPosts posts = mock(TrackerPosts.class);
  private final TrackerEventWatch watch = new TrackerEventWatch(configService, workflow, posts);
  private final TaskState working =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

  @Test
  @Tag("scenario:tracker-events/a-task-is-taken")
  void keepsTheTakenWriteForTaskNamedAfterItem() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(
                            Map.of("taken", new Event("In Progress", "taken {ticket}", null)))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);

    watch.observe(new StateWritten(Map.of(), Map.of("ABC-1", working)));

    verify(posts)
        .keep(
            "ABC-1",
            TrackerEvent.TAKEN,
            Mode.DRAFT,
            new TrackerWrite("In Progress", "taken ABC-1"));
  }

  @Test
  void writesNothingForTaskNotNamedAfterItem() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("taken", new Event("In Progress", "", null)))
                        .build()));
    when(workflow.isItemKey("scratch")).thenReturn(false);

    watch.observe(new StateWritten(Map.of(), Map.of("scratch", working)));

    verify(posts, never()).keep(any(), any(), any(), any());
  }

  @Test
  @Tag("scenario:tracker-events/an-event-nobody-configured")
  void writesNothingForAnEventNobodyConfigured() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("deployed", new Event("Done", "", null)))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);

    watch.observe(new StateWritten(Map.of(), Map.of("ABC-1", working)));

    verify(posts, never()).keep(any(), any(), any(), any());
  }

  @Test
  @Tag("scenario:tracker-events/a-request-opens")
  void fillsTheRequestLinkIntoTheOpenedWriteInPostMode() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(
                            Map.of("requestOpened", new Event("", "request {link}", "post")))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);
    TaskState opened =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/r/7")))
            .build();

    watch.observe(new StateWritten(Map.of("ABC-1", working), Map.of("ABC-1", opened)));

    verify(posts)
        .keep(
            "ABC-1",
            TrackerEvent.REQUEST_OPENED,
            Mode.POST,
            new TrackerWrite("", "request https://host/r/7"));
  }

  @Test
  @Tag("scenario:tracker-events/a-task-is-done")
  void sendsTheDoneWriteOfDroppedTaskWithNoRecord() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event("Closed", "", "post")))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);

    watch.observe(new StateWritten(Map.of("ABC-1", working), Map.of()));

    verify(posts).sendUnkept("ABC-1", new TrackerWrite("Closed", ""));
  }

  @Test
  @Tag("scenario:tracker-events/a-task-is-done")
  void sendsNoDoneWriteOfDroppedTaskWhereTheEventIsNotInPostMode() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event("Closed", "", null)))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);

    watch.observe(new StateWritten(Map.of("ABC-1", working), Map.of()));

    verify(posts, never()).sendUnkept(any(), any());
  }

  @Test
  void sendsNoDoneWriteForTaskThatNeverStarted() {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    trackerConfig()
                        .withEvents(Map.of("done", new Event("Closed", "", "post")))
                        .build()));
    when(workflow.isItemKey("ABC-1")).thenReturn(true);
    TaskState starting = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();

    watch.observe(new StateWritten(Map.of("ABC-1", starting), Map.of()));

    verify(posts, never()).sendUnkept(any(), any());
  }
}
