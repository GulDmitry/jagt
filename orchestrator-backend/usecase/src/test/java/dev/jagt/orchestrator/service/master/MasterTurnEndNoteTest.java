package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import org.junit.jupiter.api.Test;

class MasterTurnEndNoteTest {

  private final ConfigService config = mock(ConfigService.class);

  @Test
  void saysTheRoundIsWithTheMasterWhereItReadsTheHandedBackRound() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(
                    new ConfigFile.ArbiterConfig(
                        "act",
                        null,
                        null,
                        List.of("scope", "plan", "replan", "deploy", "revert"),
                        null)));

    assertThat(
            new MasterTurnEndNote(config)
                .noteFor(aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build()))
        .contains("→ with the Master for review · its verdict arrives here");
  }

  @Test
  void saysVerificationRunsFirstWhereTheRoundIsBeingVerified() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(
                    new ConfigFile.ArbiterConfig(
                        "act",
                        null,
                        null,
                        List.of("scope", "plan", "replan", "deploy", "revert"),
                        null)));

    assertThat(
            new MasterTurnEndNote(config)
                .noteFor(aliasedTask("proj", "/wt", TaskStatus.VERIFYING).build()))
        .contains("→ verification runs first · the Master reads the round once it passes");
  }

  @Test
  void saysNothingWhereNoMasterReads() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ConfigFile.ArbiterConfig("off", null, null, null, null)));

    assertThat(
            new MasterTurnEndNote(config)
                .noteFor(aliasedTask("proj", "/wt", TaskStatus.REVIEW_PENDING).build()))
        .isEmpty();
  }

  @Test
  void saysItIsTheHumansMoveWhereTheMasterLeftTheQuestionToThem() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(
                    new ConfigFile.ArbiterConfig(
                        "act",
                        null,
                        null,
                        List.of("scope", "plan", "replan", "deploy", "revert"),
                        null)));
    var task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.alias("a1"))
            .standing(sb -> sb.report(AgentReport.QUESTION).message("which database?"))
            .work(
                wb -> wb.master(Master.defaults().withUnanswered(Turn.digestOf("which database?"))))
            .build();

    assertThat(new MasterTurnEndNote(config).noteFor(task))
        .contains("→ your move · the Master left this to you");
  }
}
