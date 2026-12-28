package dev.jagt.orchestrator.service.report.reply;

import static dev.jagt.orchestrator.job.TestTaskTurnsBuilder.taskTurns;
import static dev.jagt.orchestrator.service.TestReportedBuilder.reported;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.MissLog;
import dev.jagt.orchestrator.service.turn.TurnDoors;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RefusedRepliesTest {

  private final FakeClock clock = new FakeClock();
  private final Reported handBack = reported().withStatus(TaskStatus.REVIEW_PENDING).build();
  private final Map<TaskStatus, Set<AgentReport>> allowed =
      Map.of(TaskStatus.IN_PROGRESS, Set.of(AgentReport.PLAIN, AgentReport.QUESTION));

  @TempDir private Path root;

  private StateService state;
  private RefusedReplies refused;

  @BeforeEach
  void wire() {
    state = stateService().withRoot(root).build();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    refused =
        new RefusedReplies(
            new MissLog(new JsonMapper(), paths.recordPaths(), clock),
            new TurnDoors(taskTurns().build(state, clock), new TurnMarks(state)),
            taskStops().withRoot(root).doors(state, clock));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.turn(Turn.none().relayed("deploy", "a1b2", "", 100)))
            .build());
  }

  @Test
  void recordsTheMissWithTheStepWhatCameAndWhatTheOpenStepTakes() throws IOException {
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .isEqualTo(
            "{\"at\":1792749600000,\"task\":\"ABC-42\",\"step\":\"deploy\",\"status\":\"DEPLOYED\","
                + "\"by\":\"session\",\"got\":\"REVIEW_PENDING; plain\","
                + "\"expected\":\"IN_PROGRESS; plain, question\"}\n");
  }

  @Test
  void keepsTheTurnOpenAndOwesNoStopForTheSecondRefusalInOneTurn() {
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);

    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().open()).isTrue();
    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop()).isNull();
  }

  @Test
  void owesTheMissStopForTheThirdRefusalInOneTurn() {
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop())
        .extracting(TaskStop::trigger, TaskStop::evidence)
        .containsExactly(
            TaskStop.Trigger.MISS,
            "no case of deploy takes REVIEW_PENDING; plain, only IN_PROGRESS; plain, question");
  }

  @Test
  void startsTheCountOverOnceTheMissStopIsOwed() {
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);

    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().mark(RefusedReplies.MARK))
        .isNull();
  }

  @Test
  void countsRefusalsOfOneTurnOnly() {
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);
    Turn answered = state.task("ABC-42").orElseThrow().work().turnOrNone();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.turn(answered.relayed("deploy", "c3d4", "", 200)))
            .build());

    refused.refused("ABC-42", TaskStatus.DEPLOYED, handBack, allowed);

    assertThat(state.task("ABC-42").orElseThrow().standing().pendingStop()).isNull();
  }
}
