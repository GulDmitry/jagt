package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.DEPLOY;
import static dev.jagt.orchestrator.flow.RegionIds.GIT;
import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.REPO;
import static dev.jagt.orchestrator.task.TaskStatus.DEPLOY_CONFLICT;

import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.repo.GitPhase;
import dev.jagt.orchestrator.flow.repo.RepoPhase;
import dev.jagt.statechart.StatechartBuilder;
import dev.jagt.statechart.TransitionBuilder;
import java.util.EnumSet;
import java.util.function.Predicate;

/** The regions of a task's delivery: deploy, git and repo. */
final class DeliveryRegions {

  private final Landing land;

  DeliveryRegions(Landing land) {
    this.land = land;
  }

  void deploys(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(DEPLOY, DeployPhase.NONE);
    for (DeployPhase from : DeployPhase.values()) {
      deployed(chart, from, "opened", DeployPhase.LANDING, DeployStep.Opened.class::isInstance);
    }
    for (DeployPhase from : EnumSet.of(DeployPhase.LANDING, DeployPhase.HANDED)) {
      deployed(
          chart,
          from,
          "landed",
          DeployPhase.LANDING,
          step ->
              step instanceof DeployStep.Merged
                  || step instanceof DeployStep.Fixed
                  || step instanceof DeployStep.Pushed
                  || step instanceof DeployStep.Blocked);
    }
    for (DeployPhase from : DeployPhase.values()) {
      deployed(
          chart, from, "conflicted", DeployPhase.HANDED, DeployStep.Conflicted.class::isInstance);
    }
    for (DeployPhase from : DeployPhase.values()) {
      deployed(
          chart, from, "reverted", DeployPhase.REVERTING, DeployStep.Reverted.class::isInstance);
    }
    deployed(
        chart,
        DeployPhase.HANDED,
        "discarded",
        DeployPhase.LANDING,
        DeployStep.Discarded.class::isInstance);
    deployed(
        chart,
        DeployPhase.HANDED,
        "red disproved",
        DeployPhase.LANDING,
        DeployStep.RedDisproved.class::isInstance);
    deployed(
        chart,
        DeployPhase.HANDED,
        "watched",
        DeployPhase.HANDED,
        step ->
            step instanceof DeployStep.Seen
                || step instanceof DeployStep.Referred
                || step instanceof DeployStep.Told
                || step instanceof DeployStep.Held);
    chart
        .transitions()
        .onMatching(
            DEPLOY,
            DeployPhase.HANDED,
            TaskMove.RepoLeft.class,
            "conflicted repository left",
            move -> move instanceof TaskMove.RepoLeft left && left.leavesTheRecord())
        .emitFor(move ->
            new TaskEffect.Deploys(new DeployStep.Dropped(((TaskMove.RepoLeft) move).project())))
        .to(DeployPhase.LANDING);
    chart
        .transitions()
        .onMatching(
            DEPLOY,
            DeployPhase.HANDED,
            TaskMove.DeployStepped.class,
            "conflict left",
            // A deploy step lands no status, so the guard alone already refuses it.
            move -> !(move instanceof TaskMove.DeployStepped))
        .when((active, move) ->
            active.state(LIFECYCLE) == DEPLOY_CONFLICT
                && land.land(DEPLOY_CONFLICT, move).filter(to -> to != DEPLOY_CONFLICT).isPresent())
        .emit(new TaskEffect.Deploys(new DeployStep.Cleared()))
        .to(DeployPhase.LANDING);
    deployed(
        chart,
        DeployPhase.LANDING,
        "asked",
        DeployPhase.CHECK_ASKED,
        DeployStep.Asked.class::isInstance);
    for (DeployPhase at : EnumSet.of(DeployPhase.LANDING, DeployPhase.CHECK_ASKED)) {
      deployed(chart, at, "settled bare", at, DeployStep.Bare.class::isInstance);
      deployed(chart, at, "read", at, DeployStep.ReadOn.class::isInstance);
      deployed(chart, at, "read green", at, DeployStep.Green.class::isInstance);
      deployed(chart, at, "retried", at, DeployStep.Retried.class::isInstance);
      deployed(chart, at, "red read", at, DeployStep.RedRead.class::isInstance);
    }
  }

  void gits(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(GIT, GitPhase.UNREAD);
    for (GitPhase from : GitPhase.values()) {
      TransitionBuilder<TaskMove, ChartFacts, TaskEffect, GitPhase> trusted =
          chart
              .transitions()
              .onMatching(
                  GIT,
                  from,
                  TaskMove.GitTrusted.class,
                  "trusted",
                  TaskMove.GitTrusted.class::isInstance)
              .emitFor(DeliveryRegions::trustsGit);
      if (from == GitPhase.TRUSTED) {
        trusted.internal();
      } else {
        trusted.to(GitPhase.TRUSTED);
      }
    }
    chart
        .transitions()
        .onMatching(
            GIT,
            GitPhase.TRUSTED,
            TaskMove.GitChanged.class,
            "changed",
            TaskMove.GitChanged.class::isInstance)
        .emitFor(move -> new TaskEffect.ParksGit(((TaskMove.GitChanged) move).changed()))
        .to(GitPhase.CHANGED);
    chart
        .transitions()
        .onMatching(
            GIT,
            GitPhase.CHANGED,
            TaskMove.GitChanged.class,
            "changed again",
            TaskMove.GitChanged.class::isInstance)
        .emitFor(move -> new TaskEffect.ParksGit(((TaskMove.GitChanged) move).changed()))
        .internal();
    for (GitPhase from : EnumSet.of(GitPhase.TRUSTED, GitPhase.CHANGED)) {
      chart
          .transitions()
          .onMatching(
              GIT,
              from,
              TaskMove.GitRepoJoined.class,
              "repository joined",
              TaskMove.GitRepoJoined.class::isInstance)
          .emitFor(DeliveryRegions::joinsGit)
          .internal();
    }
  }

  void repos(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {
    chart.states().region(REPO, RepoPhase.NONE);
    chart
        .transitions()
        .onMatching(
            REPO,
            RepoPhase.NONE,
            TaskMove.RepoAsked.class,
            "asked",
            TaskMove.RepoAsked.class::isInstance)
        .emitFor(move -> new TaskEffect.AsksRepo(((TaskMove.RepoAsked) move).project()))
        .to(RepoPhase.ASKED);
    chart
        .transitions()
        .onMatching(
            REPO,
            RepoPhase.ASKED,
            TaskMove.RepoAsked.class,
            "asked again",
            TaskMove.RepoAsked.class::isInstance)
        .emitFor(move -> new TaskEffect.AsksRepo(((TaskMove.RepoAsked) move).project()))
        .internal();
    chart
        .transitions()
        .onMatching(
            REPO,
            RepoPhase.ASKED,
            TaskMove.RepoUnasked.class,
            "asked no more",
            new TaskMove.RepoUnasked()::equals)
        .emit(new TaskEffect.DropsRepoRequest())
        .to(RepoPhase.NONE);
    chart
        .transitions()
        .onMatching(
            REPO,
            RepoPhase.ASKED,
            TaskMove.RepoAttached.class,
            "attached",
            TaskMove.RepoAttached.class::isInstance)
        .emitFor(move -> new TaskEffect.AttachesRepo(((TaskMove.RepoAttached) move).repo()))
        .to(RepoPhase.NONE);
    for (RepoPhase from : RepoPhase.values()) {
      chart
          .transitions()
          .onMatching(
              REPO, from, TaskMove.Placed.class, "placed", TaskMove.Placed.class::isInstance)
          .emitFor(DeliveryRegions::places)
          .to(RepoPhase.NONE);
    }
    chart
        .transitions()
        .onMatching(
            REPO,
            RepoPhase.NONE,
            TaskMove.RepoAttached.class,
            "attached unasked",
            TaskMove.RepoAttached.class::isInstance)
        .emitFor(move -> new TaskEffect.AttachesRepo(((TaskMove.RepoAttached) move).repo()))
        .internal();
  }

  private static TaskEffect trustsGit(TaskMove move) {
    return new TaskEffect.TrustsGit(((TaskMove.GitTrusted) move).trust());
  }

  private static TaskEffect joinsGit(TaskMove move) {
    return new TaskEffect.JoinsGit(((TaskMove.GitRepoJoined) move).added());
  }

  private static TaskEffect places(TaskMove move) {
    TaskMove.Placed placed = (TaskMove.Placed) move;
    return new TaskEffect.Places(placed.repos(), placed.baseBranch());
  }

  private void deployed(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart,
      DeployPhase from,
      String label,
      DeployPhase to,
      Predicate<DeployStep> matches) {
    TransitionBuilder<TaskMove, ChartFacts, TaskEffect, DeployPhase> edge =
        chart
            .transitions()
            .onMatching(
                DEPLOY,
                from,
                TaskMove.DeployStepped.class,
                label,
                move ->
                    move instanceof TaskMove.DeployStepped stepped && matches.test(stepped.step()))
            .emitFor(move -> new TaskEffect.Deploys(((TaskMove.DeployStepped) move).step()));
    if (from == to) {
      edge.internal();
    } else {
      edge.to(to);
    }
  }
}
