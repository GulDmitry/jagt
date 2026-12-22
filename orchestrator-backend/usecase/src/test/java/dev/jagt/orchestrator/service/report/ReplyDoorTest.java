package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.journal.MissLog;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class ReplyDoorTest {

  @TempDir private Path root;

  private StateService state;
  private ReplyDoor door;

  @BeforeEach
  void wireState() {
    state = stateService().withRoot(root).build();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    door =
        new ReplyDoor(
            new SessionCases(paths),
            state,
            new MissLog(new JsonMapper(), paths.recordPaths(), new FakeClock()));
  }

  @Test
  void takesNoChangesFromShipTheMasterPressedOnCleanPushedTree() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb -> wb.turn(Turn.none().relayed("ship", "d1", "", 100)))
            .build());

    Optional<String> refusal =
        OriginContext.as(
            ActionOrigin.MASTER,
            () -> door.refusal("ABC-42", TaskStatus.CI_POLLING, AgentReport.NO_CHANGES));

    assertThat(refusal).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEW_PENDING, SHIPPING, SHIPPING, PLAIN, true",
    "REVIEW_PENDING, SHIPPING, IN_PROGRESS, PLAIN, false",
    "REVIEW_PENDING, SHIPPING, SHIPPING, QUESTION, false",
    "SHIPPING, SHIPPING, SHIPPING, PLAIN, false",
    "REVIEW_PENDING, CI_POLLING, CI_POLLING, PLAIN, false"
  })
  void notesOnlyPlainReportRestatingTheStatusTheShipTurnMovedTheTaskTo(
      TaskStatus sentAt,
      TaskStatus current,
      TaskStatus reported,
      AgentReport kind,
      boolean expected)
      throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.copy(
        Path.of("../../roles/session/cases.md.dist"), root.resolve("roles/session/cases.md.dist"));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", current)
            .work(wb ->
                wb.turn(
                    Turn.none()
                        .relayed("ship", "d1", "", 100)
                        .withMark(Turn.sentKey("ship"), sentAt.name())))
            .build());

    boolean noted = door.notes("ABC-42", reported, kind);

    assertThat(noted).isEqualTo(expected);
  }

  @Test
  void notesNothingWhenNoTurnIsOpen() {
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build());

    boolean noted = door.notes("ABC-42", TaskStatus.SHIPPING, AgentReport.PLAIN);

    assertThat(noted).isFalse();
  }

  @Test
  void recordsRefusedReplyWithTheStepWhatCameAndWhatTheCasesTake() throws Exception {
    Files.createDirectories(root.resolve("roles/session"));
    Files.writeString(
        root.resolve("roles/session/cases.md"),
        """
        ## deploy

        step: deploy
        at: DEPLOYED
        by: jagt
        replies: IN_PROGRESS; plain, question
        The task is live.
        """);
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb -> wb.turn(Turn.none().relayed("deploy", "a1b2", "", 100)))
            .build());

    door.refusal("ABC-42", TaskStatus.REVIEW_PENDING, AgentReport.PLAIN);

    assertThat(Files.readString(root.resolve("records/misses.jsonl")))
        .isEqualTo(
            "{\"at\":1792749600000,\"task\":\"ABC-42\",\"step\":\"deploy\",\"status\":\"DEPLOYED\","
                + "\"by\":\"session\",\"got\":\"REVIEW_PENDING; plain\","
                + "\"expected\":\"IN_PROGRESS; plain, question\"}\n");
  }
}
