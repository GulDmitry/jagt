package dev.jagt.orchestrator.job.tracker;

import static dev.jagt.orchestrator.job.tracker.TestClosingItemBuilder.closingItem;
import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrackerCloseLogTest {

  private final TicketFacts item = closingItem().build();
  private final TaskState task = aliasedTask("proj", "/wt", TaskStatus.DEPLOYED).build();
  private final WorktreeChanges changes = mock(WorktreeChanges.class);
  private final TrackerWorkflow workflow = mock(TrackerWorkflow.class);
  private final TicketReader tickets = mock(TicketReader.class);
  private final TrackerClose close = new TrackerClose(tickets, workflow, changes);

  @Test
  void warnsThatTheReadNeverReachedTheTrackerWhereNoItemCameBack() {
    when(tickets.read("ABC-42")).thenReturn(Billed.unreadable());
    try (FakeLogCapture log = new FakeLogCapture(TrackerClose.class)) {
      close.closes("ABC-42", task);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage()).isEqualTo("close stage unreadable");
            assertThat(event.getKeyValuePairs())
                .extracting(pair -> pair.key + "=" + pair.value)
                .contains("cause=the read never reached the tracker");
          });
    }
  }

  @Test
  void warnsThatTheItemHasNoWorkflowStatusWhereTheTrackerAnswersBlank() {
    TicketFacts blank = item.withTrackerStatus("");
    when(tickets.read("ABC-42")).thenReturn(Billed.read(blank, TokenUsage.NONE));
    try (FakeLogCapture log = new FakeLogCapture(TrackerClose.class)) {
      boolean closes = close.closes("ABC-42", task);

      assertThat(closes).isFalse();
      assertThat(log.events())
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("cause=the item came back with no workflow status"));
    }
  }

  @Test
  void warnsWhyTheCloseIsHeldBackOverWorkNobodyHasCommitted() {
    when(tickets.read("ABC-42")).thenReturn(Billed.read(item, TokenUsage.NONE));
    when(workflow.closesWork(item)).thenReturn(true);
    when(changes.snapshot(task))
        .thenReturn(Map.of("proj", repoChange("proj").withTrackedChanged(true).build()));
    try (FakeLogCapture log = new FakeLogCapture(TrackerClose.class)) {
      close.closes("ABC-42", task);

      assertThat(log.events())
          .singleElement()
          .satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage()).isEqualTo("close held back");
          });
    }
  }
}
