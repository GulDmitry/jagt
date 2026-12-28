package dev.jagt.orchestrator.e2e;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

final class LifecycleRowsWorldModel {

  static final Set<String> STEPS =
      Set.of(
          "PLAN",
          "SHIP",
          "CI_RED",
          "GREEN",
          "RETRY",
          "REVIEW_ROUND",
          "DEPLOY",
          "REVERT",
          "STOP_AND_LIFT",
          "DEPLOY_CONFLICT");

  static final Map<String, String> EXCLUDED =
      Map.of(
          "DEPLOY_CONFLICT",
          "needs two repositories and a second writer on the deploy branch:"
              + " ReviewAndDeployFlowTest and MasterModeFlowTest hold it");

  private static final ReviewFacts RED =
      TestReviewFactsBuilder.reviewFacts().withPipeline("failed").build();
  private static final ReviewFacts GREEN = TestReviewFactsBuilder.reviewFacts().build();
  private static final ReviewFacts APPROVED =
      TestReviewFactsBuilder.reviewFacts().withApproved(true).build();
  private static final ReviewFacts THREADS =
      TestReviewFactsBuilder.reviewFacts()
          .withThreads(List.of("http://mr/1#note_1\nbot: tighten this"))
          .build();

  private LifecycleRowsWorldModel() {}

  static Stream<Arguments> misreports() {
    return Stream.of(
        Arguments.of(
            "red checks, the agent claims REVIEWED",
            RED,
            RED,
            "REVIEWED",
            TaskStatus.CI_FAILED,
            "CI_RED"),
        Arguments.of(
            "green unapproved, the agent claims APPROVED",
            GREEN,
            GREEN,
            "APPROVED",
            TaskStatus.REVIEWED,
            "GREEN"),
        Arguments.of(
            "open threads, the agent claims REVIEWED",
            THREADS,
            THREADS,
            "REVIEWED",
            TaskStatus.CI_POLLING,
            "REVIEW_ROUND"));
  }

  static Stream<Arguments> silentRetries() {
    return Stream.of(
        Arguments.of(
            "the agent retries and reports nothing, checks go green",
            RED,
            GREEN,
            "",
            TaskStatus.REVIEWED,
            "RETRY"),
        Arguments.of(
            "the agent retries and reports nothing, the request gets approved",
            RED,
            APPROVED,
            "",
            TaskStatus.APPROVED,
            "RETRY"),
        Arguments.of(
            "the agent retries and reports nothing, checks stay red, it stays at work",
            RED,
            RED,
            "",
            TaskStatus.IN_PROGRESS,
            "RETRY"));
  }

  static Stream<Arguments> plans() {
    return Stream.of(
        Arguments.of(
            "a plan waits, the agent hands back before it is approved",
            GREEN,
            GREEN,
            "REVIEW_PENDING",
            TaskStatus.PLAN_PENDING,
            "PLAN"));
  }

  static Stream<Arguments> ships() {
    return Stream.of(
        Arguments.of(
            "shipping, the agent claims APPROVED before it pushed",
            GREEN,
            GREEN,
            "APPROVED",
            TaskStatus.SHIPPING,
            "SHIP"));
  }

  static Stream<Arguments> deploys() {
    return Stream.of(
        Arguments.of(
            "deployed, the agent claims APPROVED again",
            APPROVED,
            APPROVED,
            "APPROVED",
            TaskStatus.DEPLOYED,
            "DEPLOY"));
  }

  static Stream<Arguments> reverts() {
    return Stream.of(
        Arguments.of(
            "reverted, the agent claims DEPLOYED",
            APPROVED,
            APPROVED,
            "DEPLOYED",
            TaskStatus.REVERTED,
            "REVERT"));
  }

  static Stream<Arguments> stopsAndLifts() {
    return Stream.of(
        Arguments.of(
            "a third report answering a round with nothing pushed stops the task, a lift frees it",
            THREADS,
            THREADS,
            "",
            TaskStatus.CI_POLLING,
            "STOP_AND_LIFT"));
  }
}
