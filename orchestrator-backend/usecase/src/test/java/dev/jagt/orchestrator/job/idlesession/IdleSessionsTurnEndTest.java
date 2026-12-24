package dev.jagt.orchestrator.job.idlesession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.AgentConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("scenario:server-environment/a-turn-ends-on-a-server")
@Tag("scenario:server-environment/a-turn-still-runs-on-a-server")
class IdleSessionsTurnEndTest {

  private static final Session TURN_ENDED =
      Session.defaults()
          .withMovedAt(7_000)
          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 8_000, null));
  private static final Session TURN_RUNS = Session.defaults().withMovedAt(7_000);

  static Stream<Arguments> turns() {
    return Stream.of(
        Arguments.of(true, TURN_ENDED, true),
        Arguments.of(true, TURN_RUNS, false),
        Arguments.of(false, TURN_ENDED, false));
  }

  @ParameterizedTest
  @MethodSource("turns")
  void endsSessionAtItsTurnEndOnlyWhereConfigured(
      boolean endAtTurnEnd, Session session, boolean ended) {
    SessionActivity activity = mock(SessionActivity.class);
    ConfigService configService = mock(ConfigService.class);
    AgentConfig agent = AgentConfig.defaults();
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    new AgentConfig(
                        agent.selection(), agent.cadence(), null, null, null, null, endAtTurnEnd)));

    boolean endable =
        new IdleSessions(activity, configService)
            .endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
                    .standing(sb -> sb.report(AgentReport.PLAIN))
                    .work(wb -> wb.session(session))
                    .build());

    assertThat(endable).isEqualTo(ended);
  }
}
