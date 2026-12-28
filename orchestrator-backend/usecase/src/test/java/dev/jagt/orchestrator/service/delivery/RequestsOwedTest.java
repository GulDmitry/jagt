package dev.jagt.orchestrator.service.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class RequestsOwedTest {

  private final BranchRequests requests = mock(BranchRequests.class);
  private final ShipModes modes = mock(ShipModes.class);
  private final RequestsOwed owed = new RequestsOwed(requests, modes);

  @ParameterizedTest
  @CsvSource({"REVIEW_PENDING, true", "SHIPPING, true", "IN_PROGRESS, false", "CI_POLLING, false"})
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void owesRequestOnlyWhileAwaitingReviewOrShipping(TaskStatus status, boolean owes) {
    assertThat(owed.owes(status)).isEqualTo(owes);
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void asksTheHostOnlyForPushedBranchesOfProjectsNoReportNamesAndJagtDoesNotShip() {
    when(requests.pushed(TaskRepo.of("shop", "/wt"))).thenReturn(true);
    when(requests.pushed(TaskRepo.of("api", "/wt-api"))).thenReturn(true);
    when(requests.pushed(TaskRepo.of("web", "/wt-web"))).thenReturn(true);
    when(modes.jagtShips("web")).thenReturn(true);
    ArgumentCaptor<Predicate<String>> skipped = ArgumentCaptor.captor();
    TaskState task =
        TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("shop", "/wt"),
                    TaskRepo.of("api", "/wt-api"),
                    TaskRepo.of("web", "/wt-web"),
                    TaskRepo.of("docs", "/wt-docs")))
            .build();

    owed.read(task, "ABC-42", Set.of("api"));

    verify(requests).unrecorded(eq(task), eq("ABC-42"), skipped.capture());
    assertThat(skipped.getValue()).rejects("shop").accepts("api").accepts("web").accepts("docs");
  }

  @Test
  @Tag("scenario:git/a-request-opened-with-an-mcp-tool")
  void answersWithWhatTheHostSaysForEachProject() {
    TaskState task = TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(requests.unrecorded(eq(task), eq("ABC-42"), any()))
        .thenReturn(Map.of("shop", new Reading.Read<>("https://host.invalid/mr/7")));

    Map<String, Reading<String>> read = owed.read(task, "ABC-42", Set.of());

    assertThat(read)
        .containsExactly(Map.entry("shop", new Reading.Read<>("https://host.invalid/mr/7")));
  }
}
