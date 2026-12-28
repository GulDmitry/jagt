package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.util.Objects;

/**
 * The flags only the record can say, filled into a move: where a head, a read or a request stands
 * against it.
 */
final class Resolving {

  private Resolving() {}

  /**
   * {@code move} with the flags only the record can say filled in: where a head or a read stands
   * against it.
   */
  static TaskMove resolved(TaskState task, TaskMove move) {
    return move instanceof TaskMove.Resolvable flagged ? filled(task, flagged) : move;
  }

  private static TaskMove filled(TaskState task, TaskMove.Resolvable move) {
    return switch (move) {
      case HostMove.HeadSeen seen ->
          new HostMove.HeadSeen(
              seen.readAt(),
              seen.tip(),
              !seen.tip().unread() && !seen.tip().value().equals(task.checks().headTip()),
              task.withChecks(c -> c.withHead(seen.tip().value()))
                  .checks()
                  .readsStaleOn(task.checks().checksTip()),
              unarmed(task));
      case HostMove.RequestLinked links -> {
        TaskState after =
            Linking.linked(
                task,
                new TaskEffect.LinksRequests(links.byProject(), links.url(), links.newRound()),
                0);
        yield new HostMove.RequestLinked(
            links.byProject(),
            links.url(),
            links.newRound(),
            !after.repos().equals(task.repos()),
            RequestPhase.of(after) == RequestPhase.OPEN);
      }
      case HostMove.MergedByGit merges ->
          new HostMove.MergedByGit(
              merges.readAt(),
              merges.project(),
              merges.merged(),
              RequestPhase.of(
                      task.withRepos(r -> r.withMerged(merges.project().value(), merges.merged())))
                  == RequestPhase.MERGED);
      case HostMove.MergedByHost merges ->
          new HostMove.MergedByHost(
              merges.readAt(),
              merges.project(),
              RequestPhase.of(task.withRepos(r -> r.withMergedByHost(merges.project().value())))
                  == RequestPhase.MERGED);
      case TaskMove.RepoLeft left ->
          new TaskMove.RepoLeft(
              left.project(),
              RequestPhase.of(task.withRepos(r -> r.withoutRepo(left.project()))),
              dropOf(task, left.project()));
      case TaskMove.MasterNoted noted ->
          new TaskMove.MasterNoted(
              noted.note(),
              MasterPhase.of(
                  task.withWork(
                      w -> w.withMaster(noted.note().applyTo(task.work().arbiterOrNone())))));
      case TaskMove.Checked.Passed passed ->
          new TaskMove.Checked.Passed(
              passed.role(),
              passed.sha(),
              CheckerPhase.of(
                      task.withWork(w ->
                          w.withRole(
                              passed.role(),
                              task.work().roleOrNone(passed.role()).withPassed(passed.sha()))),
                      passed.role())
                  == CheckerPhase.PASSED);
      case TaskMove.Checked.RoundSent sent ->
          new TaskMove.Checked.RoundSent(
              sent.role(),
              sent.digest(),
              sent.rows(),
              CheckerPhase.of(
                      task.withWork(w ->
                          w.withRole(
                              sent.role(),
                              task.work()
                                  .roleOrNone(sent.role())
                                  .withRound(sent.digest(), sent.rows()))),
                      sent.role())
                  == CheckerPhase.ROUND_OPEN);
      case HostMove.InfraCleared cleared -> new HostMove.InfraCleared(cleared.all(), unarmed(task));
      case HostMove.ChecksRead read ->
          new HostMove.ChecksRead(
              read.readAt(),
              read.hostStatus(),
              read.tip(),
              !task.checks().readsStaleOn(read.tip().value()),
              read.failing());
      case null -> throw new IllegalArgumentException("move");
    };
  }

  private static HostMove.ConflictDrop dropOf(TaskState task, String project) {
    Deployment deployment = task.work().deployment();
    if (task.standing().status() != TaskStatus.DEPLOY_CONFLICT
        || !task.placement().canLose(project)
        || deployment == null) {
      return HostMove.ConflictDrop.NONE;
    }
    return deployment
        .conflictedTarget()
        .filter(target -> target.project().equals(project))
        .map(target -> dropOf(deployment, target))
        .orElse(HostMove.ConflictDrop.NONE);
  }

  private static HostMove.ConflictDrop dropOf(Deployment deployment, Deployment.Target conflicted) {
    return switch (Objects.requireNonNull(conflicted.progress().conflict()).cause()) {
      case RED_PIPELINE -> HostMove.ConflictDrop.LANDS;
      case REVERT -> HostMove.ConflictDrop.NONE;
      case MERGE ->
          deployment.live()
              ? deployment.indexOf(conflicted.project()) < deployment.targets().size() - 1
                  ? HostMove.ConflictDrop.HOLDS
                  : HostMove.ConflictDrop.LANDS
              : HostMove.ConflictDrop.RETURNS;
    };
  }

  static InfraPhase unarmed(TaskState task) {
    return InfraPhase.of(task.withChecks(c -> c.withInfraRetries(Applying.sent(task))));
  }

  static Generation head(TaskState task) {
    return Generation.of(Generation.Kind.HEAD, task);
  }

  static Generation round(TaskState task) {
    return Generation.of(Generation.Kind.ROUND, task);
  }
}
