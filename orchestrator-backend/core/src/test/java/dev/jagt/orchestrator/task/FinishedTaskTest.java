package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.Metered;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class FinishedTaskTest {

  @Nested
  class RoutingLearning {
    @Test
    void learnsFromWhereHumanChoseToDoTheWork() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD))))
                  .build(),
              2L);

      assertThat(task.routingWorthLearningFrom()).isTrue();
    }

    @Test
    void learnsFromRoutingOfItsOwnOnlyOnceTheWorkReachedTheSharedBranch() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.TRACKER),
                              new StatusChange(TaskStatus.DEPLOYED, 2L, ActionOrigin.BOARD))))
                  .build(),
              3L);

      assertThat(task.routingWorthLearningFrom()).isTrue();
    }

    @Test
    void learnsNothingFromRoutingOfItsOwnThatNothingEverConfirmed() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.TRACKER))))
                  .build(),
              2L);

      assertThat(task.routingWorthLearningFrom()).isFalse();
    }

    @Test
    void learnsNothingFromTaskThatWasDoneInSeveralRepositoriesAtOnce() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of(null, null, TaskStatus.DONE)
                  .repos(List.of(TaskRepo.of("sc", "/wt-sc"), TaskRepo.of("api", "/wt-api")))
                  .standing(sb ->
                      sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD))))
                  .build(),
              2L);

      assertThat(task.routingWorthLearningFrom()).isFalse();
    }

    @Test
    void saysWhoOpenedItFromTheFirstStepOnly() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, ActionOrigin.BOARD),
                              new StatusChange(TaskStatus.DONE, 2L, ActionOrigin.TRACKER))))
                  .build(),
              3L);

      assertThat(task.openedBy()).isEqualTo(ActionOrigin.BOARD);
    }
  }

  @Nested
  class JudgementTiming {
    @ParameterizedTest
    @CsvSource(
        nullValues = "NULL",
        value = {
          "ready,true,true,false",
          "' Ready ',true,true,false",
          "question,true,false,true",
          "needs-work,true,false,false",
          "'  ',false,false,false",
          "NULL,false,false,false"
        })
    void readsTheMastersVerdictOnlyByItsOneWordForPassingAndForAsking(
        String verdict, boolean judged, boolean passed, boolean asked) {
      var task =
          FinishedTask.of(
              "ABC-1", TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE).build(), 2L, verdict);

      assertThat(task.judged()).isEqualTo(judged);
      assertThat(task.passed()).isEqualTo(passed);
      assertThat(task.asked()).isEqualTo(asked);
    }

    @Test
    void countsJudgementBeforeDeployWhenTheLastReviewCameBackBeforeTheFirstDeploy() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 2L, null),
                              new StatusChange(TaskStatus.DEPLOYED, 3L, null))))
                  .build(),
              4L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isTrue();
    }

    @Test
    void countsNoJudgementBeforeDeployWhenReviewCameBackAfterIt() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 2L, null),
                              new StatusChange(TaskStatus.DEPLOYED, 3L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 4L, null))))
                  .build(),
              5L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isFalse();
    }

    @Test
    void measuresAgainstTheFirstDeployWhenTheTaskWasDeployedTwice() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, null),
                              new StatusChange(TaskStatus.DEPLOYED, 2L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 3L, null),
                              new StatusChange(TaskStatus.DEPLOYED, 4L, null))))
                  .build(),
              5L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isFalse();
    }

    @Test
    void measuresAgainstTheFirstDeployEvenWhenThatWasTheVeryFirstStep() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.DEPLOYED, 1L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 2L, null),
                              new StatusChange(TaskStatus.DEPLOYED, 3L, null))))
                  .build(),
              4L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isFalse();
    }

    @Test
    void countsNoJudgementBeforeTheReviewRoundItself() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb ->
                      sb.history(
                          List.of(
                              new StatusChange(TaskStatus.NEW, 1L, null),
                              new StatusChange(TaskStatus.REVIEW_PENDING, 2L, null))))
                  .build(),
              3L);

      assertThat(task.judgedBefore(TaskStatus.REVIEW_PENDING)).isFalse();
    }

    @Test
    void countsDeployAsNeverJudgedWhenNoReviewEverCameBack() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(
                      sb -> sb.history(List.of(new StatusChange(TaskStatus.DEPLOYED, 1L, null))))
                  .build(),
              2L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isTrue();
    }

    @Test
    void countsNoJudgementBeforeStatusTheTaskNeverReached() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(sb -> sb.history(List.of(new StatusChange(TaskStatus.NEW, 1L, null))))
                  .build(),
              2L);

      assertThat(task.judgedBefore(TaskStatus.DEPLOYED)).isFalse();
    }
  }

  @Nested
  class TimeSpent {
    @Test
    void takesFromItsFirstStepToTheMomentItWasRetired() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .standing(
                      sb -> sb.history(List.of(new StatusChange(TaskStatus.NEW, 1_000L, null))))
                  .build(),
              6_000L);

      assertThat(task.tookMillis()).isEqualTo(5_000L);
    }

    @Test
    void tookNothingWhenNoStepWasEverRecorded() {
      var task =
          new FinishedTask(
              new FinishedTask.Identity("ABC-1", null, null, List.of(), null, null),
              6_000L,
              new FinishedTask.Spend(0, null, null, null),
              new FinishedTask.Course(
                  List.of(), 0, null, Map.of(), List.of(), null, null, Map.of()),
              List.of(),
              FinishedTask.Stamp.none());

      assertThat(task.tookMillis()).isZero();
    }

    @Test
    void keepsHowOftenEachStopWasSetAfterItsLift() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
                  .standing(sb -> sb.stopTally(Map.of(TaskStop.Trigger.BUDGET, 1)))
                  .build(),
              6_000L);

      assertThat(task.course().stops()).isEqualTo(Map.of(TaskStop.Trigger.BUDGET, 1));
    }

    @Test
    void readsAndWritesFinishedTaskAsOneFlatObject() {
      String usage =
          "{\"calls\":1,\"inputTokens\":10,\"cachedInputTokens\":0,\"outputTokens\":10,"
              + "\"costUsd\":0.5,\"coldStarts\":0,\"warmStarts\":0}";
      String json =
          "{\"id\":\"ABC-1\",\"alias\":\"abc\",\"title\":\"a thing\",\"projects\":[\"sc\"],"
              + "\"ticketUrl\":\"https://t/ABC-1\",\"finishedAt\":9,\"tokens\":20,\"costUsd\":0.5,"
              + "\"usage\":"
              + usage
              + ",\"agentUsage\":"
              + usage
              + ",\"history\":[{\"status\":\"NEW\",\"at\":1,\"origin\":\"BOARD\"}],\"rounds\":2,"
              + "\"checks\":\"green\",\"refusals\":{\"SESSION_LINE\":3},"
              + "\"waits\":[{\"since\":100,\"until\":700,\"why\":\"STATUS\"}],\"masterVerdict\""
              + ":\"rea"
              + "dy\","
              + "\"transcripts\":[\"/logs/a.jsonl\"]}";
      JsonMapper mapper = new JsonMapper();

      FinishedTask task = mapper.readValue(json, FinishedTask.class);

      assertThat(task.identity().id()).isEqualTo("ABC-1");
      assertThat(task.spend().costUsd()).isEqualTo(0.5);
      assertThat(task.course().refusals()).containsEntry(RefusalKind.SESSION_LINE, 3);
      assertThat(task.course().waits())
          .containsExactly(new HumanWait(100, 700, HumanWait.Why.STATUS));
      assertThat(task.transcripts()).containsExactly("/logs/a.jsonl");
      assertThat(mapper.readTree(mapper.writeValueAsString(task))).isEqualTo(mapper.readTree(json));
    }
  }

  @Nested
  class CostAndUsage {
    @Test
    void costsTheSessionAndTheReadsTogetherOnceTheSessionSpendWasRead() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .gate(gb ->
                      gb.metered(
                          new Metered(
                              TokenUsage.ofCall(10, 0, 10, 0.5),
                              new AgentSpend(
                                  TokenUsage.ofCall(10, 0, 10, 2.0), java.util.Map.of()))))
                  .build(),
              2L);

      assertThat(task.spend().costUsd()).isEqualTo(2.5);
    }

    @Test
    void costsNothingKnownWhenTheSessionSpendWasNeverRead() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .gate(gb -> gb.metered(new Metered(TokenUsage.ofCall(10, 0, 10, 0.5), null)))
                  .build(),
              2L);

      assertThat(task.spend().costUsd()).isNull();
    }

    @Test
    void carriesBothUsageBreakdownsAndTheTranscriptPaths() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .gate(gb ->
                      gb.metered(
                          new Metered(
                              TokenUsage.ofCall(10, 0, 10, 0.5),
                              new AgentSpend(
                                  TokenUsage.ofCall(30, 5, 20, 2.0),
                                  java.util.Map.of("/logs/a.jsonl", 9L)))))
                  .build(),
              2L);

      assertThat(task.spend().usage()).isEqualTo(TokenUsage.ofCall(10, 0, 10, 0.5));
      assertThat(task.spend().agentUsage()).isEqualTo(TokenUsage.ofCall(30, 5, 20, 2.0));
      assertThat(task.transcripts()).containsExactly("/logs/a.jsonl");
    }

    @Test
    void carriesNoUsageForCountThatNeverReadAnything() {
      var task =
          FinishedTask.of("ABC-1", TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE).build(), 2L);

      assertThat(task.spend().usage()).isNull();
      assertThat(task.spend().agentUsage()).isNull();
      assertThat(task.transcripts()).isEmpty();
    }

    @Test
    void readsTheCostAsLowerBoundWhenTheOwnReadsHadAnUnpricedCall() {
      var task =
          TestFinishedTaskBuilder.finishedTask()
              .withSpend(
                  new FinishedTask.Spend(
                      0,
                      1.0,
                      TokenUsage.ofUnpricedCall(10, 0, 10),
                      TokenUsage.ofCall(10, 0, 10, 1.0)))
              .build();

      assertThat(task.spend().costIsLowerBound()).isTrue();
    }

    @Test
    void readsTheCostAsLowerBoundWhenTheAgentSessionHadAnUnpricedCall() {
      var task =
          TestFinishedTaskBuilder.finishedTask()
              .withSpend(
                  new FinishedTask.Spend(
                      0,
                      1.0,
                      TokenUsage.ofCall(10, 0, 10, 1.0),
                      TokenUsage.ofUnpricedCall(10, 0, 10)))
              .build();

      assertThat(task.spend().costIsLowerBound()).isTrue();
    }

    @Test
    void readsTheCostAsCompleteWhenEveryCallWasPriced() {
      var task =
          TestFinishedTaskBuilder.finishedTask()
              .withSpend(
                  new FinishedTask.Spend(
                      0, 1.0, TokenUsage.ofCall(10, 0, 10, 0.5), TokenUsage.ofCall(10, 0, 10, 0.5)))
              .build();

      assertThat(task.spend().costIsLowerBound()).isFalse();
    }

    @Test
    void readsNoCostAsNoBoundWhateverTheUnpricedCalls() {
      var task =
          TestFinishedTaskBuilder.finishedTask()
              .withSpend(
                  new FinishedTask.Spend(0, null, TokenUsage.ofUnpricedCall(10, 0, 10), null))
              .build();

      assertThat(task.spend().costIsLowerBound()).isFalse();
    }
  }

  @Nested
  class StartRungAndType {
    @Test
    void keepsTheStartRungAndTrackerTypeOfTheChoreTask() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .ticket(ticket -> ticket.trackerType("chore"))
                  .work(work ->
                      work.session(Session.defaults().withRung(new Session.StartRung(1, "sonnet"))))
                  .build(),
              2L);

      assertThat(task.course().startRung()).isEqualTo(new Session.StartRung(1, "sonnet"));
      assertThat(task.identity().type()).isEqualTo("chore");
    }

    @Test
    void writesTheRungAndTypeIntoTheRow() {
      var task =
          FinishedTask.of(
              "ABC-1",
              TaskStateBuilder.of("sc", "/wt", TaskStatus.DONE)
                  .ticket(ticket -> ticket.trackerType("chore"))
                  .work(work ->
                      work.session(Session.defaults().withRung(new Session.StartRung(1, "sonnet"))))
                  .build(),
              2L);

      String row = new JsonMapper().writeValueAsString(task);

      assertThat(row)
          .contains("\"type\":\"chore\"")
          .contains("\"startRung\":{\"index\":1,\"model\":\"sonnet\"}");
    }

    @Test
    void readsAnOldRowWithoutRungOrTypeAsUnknown() {
      String oldRow =
          "{\"id\":\"ABC-1\",\"projects\":[\"sc\"],\"finishedAt\":9,\"tokens\":0,"
              + "\"history\":[],\"rounds\":0}";

      FinishedTask task = new JsonMapper().readValue(oldRow, FinishedTask.class);

      assertThat(task.identity().type()).isNull();
      assertThat(task.course().startRung()).isNull();
    }

    @Test
    @Tag("scenario:refine/a-finished-task-names-its-briefs")
    void writesTheBriefDigestsAndTheMasterModelIntoTheRowAndReadsThemBack() {
      FinishedTask stamped =
          TestFinishedTaskBuilder.finishedTask()
              .build()
              .withStamp(new FinishedTask.Stamp(Map.of("master", "3f2a9c1b0d4e"), "opus"));
      JsonMapper mapper = new JsonMapper();

      String row = mapper.writeValueAsString(stamped);
      FinishedTask read = mapper.readValue(row, FinishedTask.class);

      assertThat(row)
          .contains("\"briefs\":{\"master\":\"3f2a9c1b0d4e\"}", "\"masterModel\":\"opus\"");
      assertThat(read.stamp()).isEqualTo(stamped.stamp());
    }

    @Test
    @Tag("scenario:refine/a-finished-task-names-its-briefs")
    void readsAnOldRowWithoutStampAsUnstamped() {
      String oldRow =
          "{\"id\":\"ABC-1\",\"projects\":[\"sc\"],\"finishedAt\":9,\"tokens\":0,"
              + "\"history\":[],\"rounds\":0}";

      FinishedTask task = new JsonMapper().readValue(oldRow, FinishedTask.class);

      assertThat(task.stamp().judgedUnder()).isEqualTo("unstamped");
    }

    @Test
    @Tag("scenario:refine/a-finished-task-names-its-briefs")
    void namesTheMasterBriefAndModelItJudgedUnder() {
      FinishedTask.Stamp inherited = new FinishedTask.Stamp(Map.of("master", "3f2a9c1b0d4e"), null);

      assertThat(inherited.judgedUnder()).isEqualTo("master brief 3f2a9c1b0d4e, model inherited");
    }
  }
}
