package dev.jagt.orchestrator.task;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TaskStateRoundTest {

  @Nested
  class RequestWindowAndAge {
    @Test
    void opensNewPollingWindowForEveryRoundShippedOntoTheSameRequest() {
      TaskState polling =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/9")))
              .round(rb -> rb.mrCreatedAt(1_000L).lastPolledAt(9_000L))
              .build();

      TaskState round = polling.withRequests(r -> r.withReviewRound("https://host/mr/9", 2_000L));

      assertThat(round.round().mrCreatedAt()).isEqualTo(2_000L);
      assertThat(round.round().lastPolledAt()).isZero();
      assertThat(round.placement().primary().mrUrl()).isEqualTo("https://host/mr/9");
    }

    @Test
    void keepsKnownRequestAgeWhenReadCannotSayWhenItWasOpened() {
      TaskState stamped =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
              .round(rb -> rb.requestOpenedAt(1_700_000_000_000L))
              .build();

      assertThat(stamped.withRound(r -> r.withRequestOpenedAt(0)).round().requestOpenedAt())
          .isEqualTo(1_700_000_000_000L);
    }

    @Test
    void datesRequestItJustOpenedByTheClockInsteadOfLeavingTheAgeBlank() {
      TaskState stamped =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
              .round(rb -> rb.requestOpenedAt(1_700_000_000_000L))
              .build();

      long opened =
          stamped
              .withRequests(r -> r.withMrUrl("http://mr/2", 1_700_000_005_000L))
              .round()
              .requestOpenedAt();

      assertThat(opened).isEqualTo(1_700_000_005_000L);
      assertThat(
              stamped
                  .withRequests(r -> r.withMrUrl("http://mr/1", 1_700_000_005_000L))
                  .round()
                  .requestOpenedAt())
          .isEqualTo(1_700_000_000_000L);
    }

    @Test
    void followsTheConfigDefaultForAutoReviewOnlyWhereTheTaskSetNone() {
      TaskState on =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
              .round(rb -> rb.autoReview(true))
              .build();
      TaskState off =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW)
              .round(rb -> rb.autoReview(false))
              .build();
      TaskState unset = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();

      assertThat(on.round().autoReviewEnabled(false)).isTrue();
      assertThat(off.round().autoReviewEnabled(true)).isFalse();
      assertThat(unset.round().autoReviewEnabled(true)).isTrue();
      assertThat(unset.round().autoReviewEnabled(false)).isFalse();
    }

    @Test
    void keepsTheLastPollAndTheRemoteUrlItWasGiven() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
              .repos(List.of(TaskRepo.of("php", "/wt/php"), TaskRepo.of("java", "/wt/java")))
              .build();

      TaskState noted =
          task.withRound(r -> r.withLastPolledAt(42))
              .withRepos(r -> r.mapRepo("java", repo -> repo.withRemoteUrl("git@host:g/java.git")));

      assertThat(noted.round().lastPolledAt()).isEqualTo(42);
      assertThat(noted.placement().repo("java").orElseThrow().remoteUrl())
          .isEqualTo("git@host:g/java.git");
      assertThat(noted.placement().repo("php").orElseThrow().remoteUrl()).isNull();
    }
  }

  @Nested
  class RequestRepository {
    @Test
    void keepsReviewRequestOnTheRepositoryItBelongsTo() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("php", "/wt/php"), TaskRepo.of("java", "/wt/java")))
              .build();

      TaskState shipped =
          task.withRequests(r ->
              r.withReviewRound("php", "https://host/php/mr/1", 2_000)
                  .withReviewRound("java", "https://host/java/mr/2", 2_000));

      assertThat(shipped.placement().repo("php").orElseThrow().mrUrl())
          .isEqualTo("https://host/php/mr/1");
      assertThat(shipped.placement().repo("java").orElseThrow().mrUrl())
          .isEqualTo("https://host/java/mr/2");
      assertThat(shipped.placement().hasReviewRequest()).isTrue();
    }

    @Test
    void findsTheReviewRequestOfOneProjectAndNoneForProjectWithoutOne() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(
                  List.of(
                      TaskRepo.of("php", "/wt/php").withMrUrl("https://host/php/mr/1"),
                      TaskRepo.of("java", "/wt/java"),
                      TaskRepo.of("web", "/wt/web").withMrUrl(" ")))
              .build();

      assertThat(task.placement().reviewRequestOf("php")).contains("https://host/php/mr/1");
      assertThat(task.placement().reviewRequestOf("java")).isEmpty();
      assertThat(task.placement().reviewRequestOf("web")).isEmpty();
    }
  }

  @Nested
  class ShipRoundRepository {
    @Test
    void keepsWhatWasReadWhenTheLinkHasNotChanged() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
              .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/1")))
              .round(rb -> rb.approved(true))
              .build()
              .withChecks(c -> c.toBuilder().pipelineStatus("success").build());

      assertThat(task.withRequests(r -> r.withMrUrl("https://host/mr/1", 2_000)).round().approved())
          .isTrue();
    }

    @Test
    void recordsOneRoundForShipAcrossRepositoriesCarryingTheSessionRepositoryLink() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("php", "/wt/php"), TaskRepo.of("java", "/wt/java")))
              .build();

      TaskState shipped =
          task.withRequests(r ->
              r.withReviewRound(
                  Map.of("php", "https://host/php/mr/1", "java", "https://host/java/mr/2"), 2_000));

      assertThat(shipped.placement().repo("php").orElseThrow().mrUrl())
          .isEqualTo("https://host/php/mr/1");
      assertThat(shipped.placement().repo("java").orElseThrow().mrUrl())
          .isEqualTo("https://host/java/mr/2");
      assertThat(shipped.placement().mrUrl()).isEqualTo("https://host/php/mr/1");
    }

    @Test
    void leavesTheSessionRepositoryUnlinkedWhenTheShipLandedOnlyInAnother() {
      TaskState task =
          TaskStateBuilder.of(null, null, TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("php", "/wt/php"), TaskRepo.of("java", "/wt/java")))
              .build();

      TaskState shipped =
          task.withRequests(
              r -> r.withReviewRound(Map.of("java", "https://host/java/mr/2"), 2_000));

      assertThat(shipped.placement().repo("php").orElseThrow().mrUrl()).isNull();
      assertThat(shipped.placement().repo("java").orElseThrow().mrUrl())
          .isEqualTo("https://host/java/mr/2");
      assertThat(shipped.placement().mrUrl()).isEqualTo("https://host/java/mr/2");
      assertThat(shipped.round().mrCreatedAt()).isEqualTo(2_000);
    }

    @Test
    void leavesTheTaskAloneWhenShipLandedInNoRepository() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

      assertThat(task.withRequests(r -> r.withReviewRound(Map.of(), 2_000))).isSameAs(task);
    }
  }
}
