package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.ticket.TrackerEvent;
import dev.jagt.orchestrator.task.ticket.TrackerPost;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesTrackerPostVerbTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "CI_POLLING", "DEPLOYED"})
  @Tag("scenario:tracker-events/a-person-approves")
  void offersApprovePostOnlyWhileTrackerPostWaitsForApproval(TaskStatus status) {
    TaskState drafted =
        TaskStateBuilder.of("proj", "/wt", status)
            .ticket(ticket ->
                ticket.trackerPosts(
                    List.of(
                        new TrackerPost(
                            TrackerEvent.TAKEN,
                            TrackerPost.State.DRAFT,
                            new TrackerWrite("In Progress", "")))))
            .build();
    TaskState posted =
        TaskStateBuilder.of("proj", "/wt", status)
            .ticket(ticket ->
                ticket.trackerPosts(
                    List.of(
                        new TrackerPost(
                            TrackerEvent.TAKEN,
                            TrackerPost.State.POSTED,
                            new TrackerWrite("In Progress", "")))))
            .build();

    assertThat(rules.allows(status, TaskAction.APPROVE_POST, Facts.projected(drafted))).isTrue();
    assertThat(rules.allows(status, TaskAction.APPROVE_POST, Facts.projected(posted))).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "IN_PROGRESS", "CI_FAILED", "DEPLOYED"})
  @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
  void offersShelveInAnyStatus(TaskStatus status) {
    TaskState task = TaskStateBuilder.of("proj", "/wt", status).build();

    assertThat(rules.allows(status, TaskAction.SHELVE, Facts.projected(task))).isTrue();
  }
}
