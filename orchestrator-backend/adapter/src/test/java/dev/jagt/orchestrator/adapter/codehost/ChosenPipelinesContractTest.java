package dev.jagt.orchestrator.adapter.codehost;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.HostPipelines;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class ChosenPipelinesContractTest {

  static final String PROJECT = "shop";
  static final String REMOTE = "https://git.example.invalid/shop/web.git";
  static final String RED_SHA = "0123abc";
  static final String QUIET_SHA = "4567def";
  static final String RUN_URL = "https://git.example.invalid/shop/web/actions/runs/9";
  static final String UNKNOWN_RUN_URL = "https://git.example.invalid/shop/web/actions/runs/99";
  static final FailedJob BUILD_FAILED = new FailedJob("77", "build", "failure", false);

  abstract HostPipelines host();

  @Test
  void onCommitAnswersTheWorstRunOfTheCommit() {
    assertThat(host().onCommit(PROJECT, REMOTE, RED_SHA))
        .isEqualTo(new Reading.Read<>(new CommitPipeline("failed", RUN_URL)));
  }

  @Test
  void onCommitAnswersNoneForTheCommitThatRanNothing() {
    assertThat(host().onCommit(PROJECT, REMOTE, QUIET_SHA))
        .isEqualTo(new Reading.Read<>(new CommitPipeline("none", "")));
  }

  @Test
  void onBranchSinceAnswersNoneWhereNoRunFollowedTheCommit() {
    assertThat(host().onBranchSince(PROJECT, REMOTE, "main", QUIET_SHA))
        .isEqualTo(new Reading.Read<>(new CommitPipeline("none", "")));
  }

  @Test
  void failedJobsListsTheJobsThatFailedInTheRun() {
    assertThat(host().failedJobs(PROJECT, RUN_URL))
        .isEqualTo(new Reading.Read<>(List.of(BUILD_FAILED)));
  }

  @Test
  void failedJobsFailsForTheRunTheHostDoesNotKnow() {
    assertThat(host().failedJobs(PROJECT, UNKNOWN_RUN_URL))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void retryFailedAnswersWhereTheRunIsKnown() {
    assertThat(host().retryFailed(PROJECT, RUN_URL).facts()).isPresent();
  }

  @Test
  void retryFailedFailsForTheRunTheHostDoesNotKnow() {
    assertThat(host().retryFailed(PROJECT, UNKNOWN_RUN_URL).facts()).isEmpty();
  }
}
