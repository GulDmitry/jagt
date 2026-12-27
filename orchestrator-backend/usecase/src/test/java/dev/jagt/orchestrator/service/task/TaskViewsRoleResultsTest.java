package dev.jagt.orchestrator.service.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskViewsRoleResultsTest {

  @Test
  void viewCarriesWhatEachCheckerFoundForTheTask() {
    StateService stateService = mock(StateService.class);
    ConfigService configService = mock(ConfigService.class);
    when(stateService.tasks())
        .thenReturn(
            Map.of("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build()));
    when(configService.load()).thenReturn(ConfigFile.defaults());
    TaskView.RoleResult found =
        new TaskView.RoleResult("acceptance", AcceptanceEnding.PASSED, "abc123", "http://mr/1", 5L);
    TaskViews views =
        TestTaskViewsBuilder.defaults()
            .withResults((_, _) -> List.of(found))
            .build(stateService, configService, mock(SessionScreens.class));

    assertThat(views.all())
        .singleElement()
        .extracting(view -> view.live().roleResults())
        .isEqualTo(List.of(found));
  }
}
