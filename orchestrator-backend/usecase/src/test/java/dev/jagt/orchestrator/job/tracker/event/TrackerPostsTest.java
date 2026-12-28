package dev.jagt.orchestrator.job.tracker.event;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerEventWrite.Mode;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrackerPostsTest {

  @TempDir private Path root;
  private final TrackerWriter writer = mock(TrackerWriter.class);
  private final TrackerWrite write = new TrackerWrite("In Progress", "taken");
  private StateService state;
  private TrackerPosts posts;

  @BeforeEach
  void aTaskInTheState() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    posts = new TrackerPosts(state, writer);
  }

  @Test
  @Tag("scenario:tracker-events/a-draft-waits-for-a-person")
  void keepsDraftAndSendsNothingInDraftMode() {
    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.DRAFT, write);
    posts.sendDue();

    assertThat(state.task("ABC-1").orElseThrow().ticket().trackerPosts())
        .containsExactly(new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.DRAFT, write));
    verify(writer, never()).write("ABC-1", write);
  }

  @Test
  void keepsApprovedAndSendsNothingBeforeTheDueRunInPostMode() {
    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.POST, write);

    assertThat(state.task("ABC-1").orElseThrow().ticket().trackerPosts())
        .containsExactly(new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.APPROVED, write));
    verify(writer, never()).write("ABC-1", write);
  }

  @Test
  @Tag("scenario:tracker-events/a-post-mode-event-is-sent")
  void sendsTheApprovedWriteAndRecordsItPosted() {
    when(writer.write("ABC-1", write)).thenReturn(true);
    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.POST, write);

    posts.sendDue();

    assertThat(state.task("ABC-1").orElseThrow().ticket().trackerPosts())
        .containsExactly(new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.POSTED, write));
  }

  @Test
  @Tag("scenario:tracker-events/an-event-reached-twice")
  void sendsAnEventOnceHoweverOftenItIsReachedAndDueRuns() {
    when(writer.write("ABC-1", write)).thenReturn(true);

    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.POST, write);
    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.POST, write);
    posts.sendDue();
    posts.sendDue();

    verify(writer, times(1)).write("ABC-1", write);
  }

  @Test
  @Tag("scenario:tracker-events/a-write-does-not-land")
  void returnsWriteThatDidNotLandToDraftForPersonToApprove() {
    when(writer.write("ABC-1", write)).thenReturn(false);
    posts.keep("ABC-1", TrackerEvent.TAKEN, Mode.POST, write);

    posts.sendDue();

    assertThat(state.task("ABC-1").orElseThrow().ticket().trackerPosts())
        .containsExactly(new TrackerPost(TrackerEvent.TAKEN, TrackerPost.State.DRAFT, write));
  }

  @Test
  void sendsUnkeptWriteOnceAtTheNextDueRun() {
    posts.sendUnkept("ABC-9", write);

    posts.sendDue();
    posts.sendDue();

    verify(writer, times(1)).write("ABC-9", write);
  }
}
