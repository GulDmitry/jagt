package dev.jagt.orchestrator.notify.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.view.Attention;
import dev.jagt.orchestrator.flow.view.Owner;
import dev.jagt.orchestrator.flow.view.Phase;
import dev.jagt.orchestrator.notify.template.sphere.PointSubject;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PlaceholdersTest {

  private static final String REQUEST = "https://host.example/mr/1";

  private final CodeHost codeHost = mock(CodeHost.class);
  private final NextMove next = mock(NextMove.class);
  private final Placeholders placeholders =
      new Placeholders(new BoardUrl("8290", ""), next, mock(ConfigService.class), codeHost);
  private final TaskState task =
      TaskStateBuilder.of("api", "/wt/ABC-42-api", TaskStatus.IN_PROGRESS)
          .repos(List.of(TaskRepo.of("api", "/wt/ABC-42-api").withMrUrl(REQUEST)))
          .build();
  private final Notification sent =
      Notification.fromAgent("acceptance-passed", "ABC-42", "acceptance passed", "tip");

  @Test
  @Tag("scenario:notification-routing/the-request-s-title")
  void readsTheRequestTitleFromTheCodeHostAndTheRequestAsItsLink() {
    when(codeHost.requestTitle("api", REQUEST)).thenReturn(new Reading.Read<>("ABC-42 Fix login"));
    when(next.of(any()))
        .thenReturn(
            new Move(
                Phase.BUILD, Owner.YOU, Attention.REQUIRED, "read the plan", List.of(), null, "h"));

    Values values = placeholders.of(new PointSubject(Optional.of(task), sent));

    assertThat(values.all())
        .containsEntry("requestTitle", "ABC-42 Fix login")
        .containsEntry("request", REQUEST);
  }

  @Test
  @Tag("scenario:notification-routing/a-value-cannot-be-read")
  void cannotReadTheRequestTitleWhenTheCodeHostAnswersNone() {
    when(codeHost.requestTitle("api", REQUEST)).thenReturn(new Reading.Gone<>());

    Values values = placeholders.of(new PointSubject(Optional.of(task), sent));

    assertThat(values.of("requestTitle")).isEmpty();
  }

  @Test
  void holdsNoRequestTitleWhereTheTaskHasNoRequest() {
    TaskState without =
        TaskStateBuilder.of("api", "/wt/ABC-42-api", TaskStatus.IN_PROGRESS).build();

    Values values = placeholders.of(new PointSubject(Optional.of(without), sent));

    assertThat(values.of("requestTitle")).contains("");
  }

  @Test
  @Tag("scenario:notification-routing/a-placeholder-is-added")
  void givesTheRouteTextTheWhenEntryAndTheModelInputOneCatalogue() {
    Values values = placeholders.of(new PointSubject(Optional.empty(), sent));

    assertThat(values.all().keySet()).containsExactlyInAnyOrderElementsOf(placeholders.names());
    assertThat(placeholders.names()).containsAll(placeholders.taskNames());
  }

  @Test
  void leavesTheTaskPlaceholdersOutOfThoseThatStandForAnyPoint() {
    assertThat(placeholders.taskNames()).doesNotContain("title", "body", "board");
  }
}
