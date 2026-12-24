package dev.jagt.orchestrator.capability;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ApprovePostCapabilityTest {

  @TempDir private Path root;
  private StateService state;

  @BeforeEach
  void aTaskWithOneDraftAndOnePostedWrite() {
    state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .ticket(ticket ->
                ticket.trackerPosts(
                    List.of(
                        new TrackerPost(
                            TrackerEvent.TAKEN,
                            TrackerPost.State.POSTED,
                            new TrackerWrite("In Progress", "")),
                        new TrackerPost(
                            TrackerEvent.REQUEST_OPENED,
                            TrackerPost.State.DRAFT,
                            new TrackerWrite("", "link")))))
            .build());
  }

  @Test
  @Tag("scenario:tracker-events/a-person-approves")
  void approvesTheDraftAndLeavesThePostedWriteAlone() {
    new ApprovePostCapability(state).run("ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().ticket().trackerPosts())
        .extracting(TrackerPost::event, TrackerPost::state)
        .containsExactly(
            tuple(TrackerEvent.TAKEN, TrackerPost.State.POSTED),
            tuple(TrackerEvent.REQUEST_OPENED, TrackerPost.State.APPROVED));
  }

  @Test
  void leavesNoDraftWaitingOnceApproved() {
    new ApprovePostCapability(state).run("ABC-1");

    assertThat(state.task("ABC-1").orElseThrow().ticket().hasDraft()).isFalse();
  }
}
