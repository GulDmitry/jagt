package dev.jagt.orchestrator.service.task;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskViewsColdTest {

  @TempDir private Path worktree;

  private final StateService stateService = mock(StateService.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final SessionScreens screens = mock(SessionScreens.class);

  @BeforeEach
  void setUp() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withSession(w.session().withMovedAt(1_000)));
    when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));
    when(configService.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  @Tag("scenario:cold-prompts/a-question-waits-while-the-session-is-warm")
  void goesColdOneConfiguredLifetimeAfterTheSessionsLastSign() {
    AgentTranscript expiring = mock(AgentTranscript.class);
    when(expiring.cacheExpires(Duration.ofHours(1))).thenReturn(true);
    TaskViews views =
        TestTaskViewsBuilder.defaults()
            .withRoles(sessionRoles().withTranscript(expiring).build())
            .build(stateService, configService, screens);

    assertThat(views.all())
        .singleElement()
        .extracting(view -> view.live().coldAt())
        .isEqualTo(3_601_000L);
  }

  @Test
  @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
  void goesColdNeverWhereTheSessionsRuntimeKeepsItsCacheForever() {
    TaskViews views = TestTaskViewsBuilder.defaults().build(stateService, configService, screens);

    assertThat(views.all()).singleElement().extracting(view -> view.live().coldAt()).isEqualTo(0L);
  }
}
