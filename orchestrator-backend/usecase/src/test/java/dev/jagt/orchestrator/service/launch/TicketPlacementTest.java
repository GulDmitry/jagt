package dev.jagt.orchestrator.service.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TicketPlacementTest {

  private final TicketReader tickets = mock(TicketReader.class);
  private final ProjectRouting routing = mock(ProjectRouting.class);
  private final TrackerWorkflow workflow = mock(TrackerWorkflow.class);
  private final TicketPlacement placement = new TicketPlacement(tickets, routing, workflow);

  @Nested
  class RouterPlacement {
    @Test
    void refusesAnItemTheRouterCouldNotPlaceRatherThanPickingRepository() {
      when(routing.projectFor(any()))
          .thenReturn(new ProjectRouting.Undecided("placed in no configured project"));
      TicketFacts item =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-42")
              .withTitle("Widget layout is off")
              .withUrl("https://tracker/ABC-42");

      var outcome = placement.place("ABC-42", Billed.read(item, TokenUsage.NONE), null);

      assertThat(outcome)
          .isEqualTo(
              new TicketPlacement.Refused(
                  "error: ABC-42 not placed in a configured project:"
                      + " placed in no configured project — say which: do ABC-42 <project>"));
    }

    @Test
    void asksTheRouterWhereToPutAnItemNobodyNamedProjectFor() {
      when(routing.projectFor(any())).thenReturn(new ProjectRouting.Placed(List.of("group-a")));
      TicketFacts item =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-42")
              .withTitle("Widget layout is off")
              .withUrl("https://tracker/ABC-42");

      var outcome = placement.place("ABC-42", Billed.read(item, TokenUsage.NONE), null);

      assertThat(outcome).isEqualTo(new TicketPlacement.Placed(item, List.of("group-a")));
    }

    @Test
    void asksNoRouterWhereHumanNamedTheProjects() {
      TicketFacts item =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-42")
              .withTitle("Widget layout is off")
              .withUrl("https://tracker/ABC-42");

      var outcome =
          placement.place("ABC-42", Billed.read(item, TokenUsage.NONE), List.of("web", "api"));

      assertThat(outcome).isEqualTo(new TicketPlacement.Placed(item, List.of("web", "api")));
      verify(routing, never()).projectFor(any());
    }

    @Test
    void tellsTheRouterOnlyOfPlacementHumanMade() {
      placement.created("ABC-123", null, TokenUsage.NONE);

      verify(routing, never()).placedByHand(anyString(), anyString());
    }

    @Test
    void tellsTheRouterWhereHumanPlacedTheItem() {
      placement.created("ABC-123", List.of("web", "api"), TokenUsage.NONE);

      verify(routing).placedByHand("ABC-123", "web");
    }

    @Test
    void placesAnItemInNoProjectWithoutAskingTheRouter() {
      TicketFacts item =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-42")
              .withTitle("Widget layout is off")
              .withUrl("https://tracker/ABC-42");

      var outcome = placement.unplaced("ABC-42", Billed.read(item, TokenUsage.NONE));

      assertThat(outcome).isEqualTo(new TicketPlacement.Placed(item, List.of()));
      verifyNoInteractions(routing);
    }
  }

  @Nested
  class TrackerReadRefusals {
    @Test
    void refusesWhenTheTrackerSaysThereIsNoSuchItem() {
      var outcome =
          placement.place(
              "ABC-42",
              Billed.read(TicketFacts.defaults(), TokenUsage.ofCall(38_000, 0, 60, 0.41)),
              null);

      assertThat(outcome)
          .isEqualTo(
              new TicketPlacement.Refused(
                  "error: no such item: ABC-42 (the tracker says so) — no task created"));
    }

    @Test
    void saysTheReadFailedInsteadOfCallingTheTicketMissing() {
      var outcome = placement.place("ABC-42", Billed.unreadable(), null);

      assertThat(outcome)
          .isEqualTo(
              new TicketPlacement.Refused(
                  "error: read failed: ABC-42 (cause in the log) — no task created"));
    }

    @Test
    void carriesTheReadsOwnSentenceWhenItSaysWhatStoppedIt() {
      var outcome =
          placement.place(
              "ABC-42",
              new Billed<>(
                  new Reading.Unreadable<>(Observation.Cause.FAILED),
                  TokenUsage.NONE,
                  "Atlassian MCP needs authentication",
                  0),
              null);

      assertThat(outcome)
          .isEqualTo(
              new TicketPlacement.Refused(
                  "error: read failed: ABC-42 — Atlassian MCP needs authentication — no task"
                      + " created"));
    }

    @Test
    void refusesWhenTheReadAnsweredAboutDifferentItem() {
      when(workflow.isItemKey("ABC-99")).thenReturn(true);
      when(workflow.isItemKey("ABC-42")).thenReturn(true);
      TicketFacts other =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-99")
              .withTitle("Widget layout is off")
              .withTrackerProject("ABC")
              .withUrl("https://tracker/ABC-99");

      var outcome = placement.place("ABC-42", Billed.read(other, TokenUsage.NONE), null);

      assertThat(((TicketPlacement.Refused) outcome).message())
          .contains("asked for ABC-42 and got ABC-99 back", "no task created");
    }

    @Test
    void refusesAnItemTheReadAnsweredWithoutKeyTitleOrLink() {
      var outcome =
          placement.place(
              "ABC-42",
              Billed.read(TicketFacts.defaults().withExists(true), TokenUsage.NONE),
              null);

      assertThat(outcome)
          .isEqualTo(
              new TicketPlacement.Refused(
                  "error: read incomplete: ABC-42 (no key, title or url) — no task created"));
    }
  }

  @Nested
  class ReadAndCharge {
    @Test
    void chargesTheReadToTheTaskItNamed() {
      TokenUsage spent = TokenUsage.ofCall(25_000, 0, 170, 0.05);

      placement.created("ABC-123", null, spent);

      verify(tickets).charge("ABC-123", spent);
    }

    @Test
    void readsTicketThroughTheTrackerReader() {
      TicketFacts item =
          TicketFacts.defaults()
              .withExists(true)
              .withKey("ABC-42")
              .withTitle("Widget layout is off")
              .withUrl("https://tracker/ABC-42");
      Billed<TicketFacts> read = Billed.read(item, TokenUsage.NONE);
      when(tickets.read("ABC-42")).thenReturn(read);

      assertThat(placement.read("ABC-42")).isSameAs(read);
    }

    @Test
    void namesAnItemOnlyWhereTheWorkflowKnowsItsKey() {
      when(workflow.isItemKey("ABC-42")).thenReturn(true);

      assertThat(placement.namesAnItem("ABC-42")).isTrue();
      assertThat(placement.namesAnItem("feature/widget")).isFalse();
    }
  }
}
