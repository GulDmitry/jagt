package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TaskStateWorkTest {

  @Nested
  class StopLifecycle {
    @Test
    void keepsStopWrittenInsideTheLoopBeforeTheStopStoodOnTheTask() {
      TaskState task =
          new JsonMapper()
              .readValue(
                  """
                  {"project":"demo","worktreePath":"/wt","status":"IN_PROGRESS","lastActiveTimestamp":5,
                   "mrCreatedAt":0,"lastPolledAt":0,"loop":{"rounds":[{"at":1,"threads":4,"failing":"","digest":"a"}],"since":1,
                           "stop":{"trigger":"ROUNDS","at":2,"evidence":"verify sent 3 rounds running in 24h"}}}\
                  """,
                  TaskState.class);

      assertThat(task.work().stop())
          .isEqualTo(
              new TaskStop(TaskStop.Trigger.ROUNDS, 2, "verify sent 3 rounds running in 24h"));
      assertThat(task.round().trailOrNone().rounds()).hasSize(1);
    }

    @Test
    void keepsTheStopAndTheTrailItWasGivenAndClearsTheStopOnLift() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskStop stop = new TaskStop(TaskStop.Trigger.ROUNDS, 2, "verify sent 3 rounds running");
      RoundTrail trail = RoundTrail.none().withRound(new RoundTrail.Round(1, 4, "", "a", ""));

      TaskState stopped = task.withWork(w -> w.withStop(stop)).withRound(r -> r.withTrail(trail));
      TaskState lifted = stopped.lifted(9);

      assertThat(stopped.work().stopped()).isTrue();
      assertThat(stopped.work().stop()).isEqualTo(stop);
      assertThat(stopped.round().trailOrNone()).isEqualTo(trail);
      assertThat(lifted.work().stopped()).isFalse();
      assertThat(lifted.round().trailOrNone()).isEqualTo(RoundTrail.liftedAt(9));
    }

    @Test
    void keepsStopWhereHumansDeployLands() {
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.MISS, 5, "no case")))
              .build();

      TaskState deployed = stopped.withStatus(TaskStatus.DEPLOYED, "deployed", true, 2_000);

      assertThat(deployed.work().stopped()).isTrue();
    }

    @Test
    void endsStoppedSessionWhenTheTaskMovesOnToStatusOfItsOwn() {
      TaskState stopped =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w ->
                  w.withSession(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.GONE, 4_000, "boom"))
                          .withQuietSince(3_000)));

      TaskState moved = stopped.withStatus(TaskStatus.REVIEW_PENDING, "shipped", 5_000);

      assertThat(moved.work().session().halt()).isNull();
      assertThat(moved.work().session().quietSince()).isZero();
    }

    @Test
    void keepsAnIdleHaltWhenTheTaskMovesOnToStatusOfItsOwn() {
      TaskState idle =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w ->
                  w.withSession(
                      Session.defaults()
                          .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                          .withQuietSince(3_000)));

      TaskState moved = idle.withStatus(TaskStatus.REVIEW_PENDING, "shipped", 5_000);

      assertThat(moved.work().session().halt()).isEqualTo(idle.work().session().halt());
      assertThat(moved.work().session().quietSince()).isZero();
    }
  }

  @Nested
  class SessionAndTurn {
    @Test
    void addsTheRepositorySessionAskedForAfterItsOwnAndEndsTheRequest() {
      TaskState asked =
          TaskStateBuilder.of("api", "/wt-api", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.repoRequest("registry"))
              .build();

      TaskState added = asked.withRepo(TaskRepo.of("registry", "/wt-registry"));

      assertThat(added.placement().projects()).containsExactly("api", "registry");
      assertThat(added.work().repoRequest()).isNull();
    }

    @Test
    void asksForNoRepositoryUntilTheSessionNamesOne() {
      TaskState working = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();

      assertThat(working.work().asksForRepository()).isFalse();
    }

    @Test
    void holdsNoTurnUntilOneIsRecordedAndThenTheOneRecorded() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
      Turn relayed = Turn.none().relayed("round", "d1", "", 100);

      assertThat(task.work().turnOrNone()).isEqualTo(Turn.none());
      assertThat(task.withWork(w -> w.withTurn(relayed)).work().turnOrNone()).isEqualTo(relayed);
    }

    @Test
    void keepsTheSessionSignsAcrossSave() {
      TaskState signed =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w ->
                  w.withSession(
                      new Session(
                          5,
                          4,
                          3,
                          new Session.Halt(Session.Halt.Kind.FAILED, 6, "overloaded"),
                          2,
                          "/logs/s.jsonl",
                          9,
                          new Session.Start(
                              3, new Session.Window(Session.Window.State.RUNNING, 7, 8), null))));
      JsonMapper mapper = new JsonMapper();

      TaskState reread = mapper.readValue(mapper.writeValueAsString(signed), TaskState.class);

      assertThat(reread.work().session()).isEqualTo(signed.work().session());
    }

    @Test
    void readsTaskWrittenBeforeTheSessionWasRecordedAsOneWithNoSign() {
      TaskState old =
          new JsonMapper()
              .readValue(
                  """
                  {"project":"demo","worktreePath":"/wt","status":"IN_PROGRESS","lastActiveTimestamp":5,
                   "mrCreatedAt":0,"lastPolledAt":0}\
                  """,
                  TaskState.class);

      assertThat(old.work().session()).isEqualTo(Session.defaults());
    }

    @Test
    void readsSilenceAnOlderFileStampedOnTheTaskAsTheSessionsQuiet() {
      TaskState old =
          new JsonMapper()
              .readValue(
                  """
                  {"project":"demo","worktreePath":"/wt","status":"IN_PROGRESS","lastActiveTimestamp":5,
                   "mrCreatedAt":0,"lastPolledAt":0,"silentSince":4000,"silentBecause":"its turn failed"}\
                  """,
                  TaskState.class);

      assertThat(old.work().session().quietSince()).isEqualTo(4_000);
    }
  }

  @Nested
  class TaskSaveState {
    @Test
    void recordsRequestWithoutCountingItAsAgentActivity() {
      TaskState working =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.lastActiveAt(7_000))
              .build();

      TaskState asked = working.withWork(w -> w.withRepoRequest("registry"));

      assertThat(asked.work().asksForRepository()).isTrue();
      assertThat(asked.standing().lastActiveAt()).isEqualTo(7_000);
    }

    @Test
    void keepsTheConflictOfDeployTargetAcrossSave() {
      TaskState conflicted =
          TaskStateBuilder.of("demo", "/wt", TaskStatus.DEPLOY_CONFLICT)
              .build()
              .withWork(w ->
                  w.withDeployment(
                      new Deployment(
                          1,
                          List.of(
                              Deployment.Target.of("demo", "dev")
                                  .withConflict(
                                      Conflict.of(Deployment.Cause.RED_PIPELINE, 2)
                                          .seen(new Conflict.Progress(1, 2, "d"), 3)
                                          .toldAt(4, "stuck")
                                          .heldBy(5))),
                          0,
                          null)));
      JsonMapper mapper = new JsonMapper();

      TaskState reread = mapper.readValue(mapper.writeValueAsString(conflicted), TaskState.class);

      assertThat(reread.work().deployment()).isEqualTo(conflicted.work().deployment());
    }
  }
}
