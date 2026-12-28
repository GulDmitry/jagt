package dev.jagt.orchestrator.job.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.service.review.ReviewDrafts;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

class ShipDueProperties {

  @Property
  void noCauseNamesRequestWhileNoneIsRecorded(
      @ForAll boolean heldForHuman,
      @ForAll Optional<String> awaiting,
      @ForAll boolean shippedAsItStands,
      @ForAll boolean anythingNew,
      @ForAll boolean drafted,
      @ForAll boolean mayShip) {
    ReviewDrafts drafts = mock(ReviewDrafts.class);
    TaskStops stops = mock(TaskStops.class);
    UnansweredFindings findings = mock(UnansweredFindings.class);
    ShipContent content = mock(ShipContent.class);
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(drafts.heldForHuman(task)).thenReturn(heldForHuman);
    when(drafts.drafted(task)).thenReturn(drafted);
    when(findings.awaiting("ABC-42")).thenReturn(awaiting);
    when(content.shippedAsItStands(task)).thenReturn(shippedAsItStands);
    when(content.anythingNew(task)).thenReturn(anythingNew);
    when(stops.mayShip("ABC-42")).thenReturn(mayShip);

    Optional<ShipResult> cause =
        new ShipDue(drafts, stops, content, findings, mock(UnknownAuthors.class))
            .notDueBecause("ABC-42", task);

    assertThat(cause.map(ShipResult::cause).orElse("due")).doesNotStartWith("request");
  }
}
