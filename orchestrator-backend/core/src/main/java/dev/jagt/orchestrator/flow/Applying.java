package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/** One effect written onto the task it lands on. */
final class Applying {

  private Applying() {}

  private static @Nullable ModelTier lowered(TaskState task) {
    return task.work().tier() == null ? null : task.work().tier().lower();
  }

  private static @Nullable ModelTier raised(TaskState task) {
    return task.work().tier() == null ? null : task.work().tier().raise();
  }

  /**
   * A report ends what the Master left unanswered: a question reported afresh is a new one,
   * whatever its words.
   */
  private static TaskState reported(TaskState task, AgentReport report) {
    return task.withStanding(s -> s.withReport(report))
        .withWork(w -> w.withMaster(task.work().arbiterOrNone().withUnanswered("")));
  }

  private static TaskState placed(TaskState task, TaskEffect.Places places) {
    return task.toBuilder()
        .repos(places.repos())
        .ticket(tb -> tb.baseBranch(places.baseBranch()))
        .work(wb -> wb.repoRequest(null))
        .build();
  }

  static List<InfraRetry> sent(TaskState task) {
    return task.checks().infraRetries().stream().filter(InfraRetry::sent).toList();
  }

  private static List<InfraRetry> joined(List<InfraRetry> kept, InfraRetry retry) {
    List<InfraRetry> all = new ArrayList<>(kept);
    all.add(retry);
    return all;
  }

  static TaskState linked(TaskState task, TaskEffect.LinksRequests links, long now) {
    if (links.byProject().isEmpty()) {
      return links.newRound()
          ? task.withRequests(r -> r.withReviewRound(links.url(), now)).withStanding(active(now))
          : task.withRequests(r -> r.withMrUrl(links.url(), now));
    }
    return links.newRound()
        ? withRound(task, links, now)
        : task.withRequests(r -> r.withMrUrls(links.byProject(), now));
  }

  private static TaskState withRound(TaskState task, TaskEffect.LinksRequests links, long now) {
    TaskState linked = task.withRequests(r -> r.withReviewRound(links.byProject(), now));
    boolean landed =
        task.repos().stream()
            .anyMatch(
                repo -> repo.project() != null && links.byProject().containsKey(repo.project()));
    return landed ? linked.withStanding(active(now)) : linked;
  }

  private static UnaryOperator<Standing> active(long now) {
    return standing -> standing.toBuilder().lastActiveAt(now).build();
  }

  private static TaskState declined(
      TaskState task, String role, @Nullable String message, boolean event, long now) {
    TaskState landed = task.withStatus(TaskStatus.DEPLOYED, message, event, now);
    RoleRecord record = landed.work().roleOrNone(role);
    return landed.withWork(w -> w.withRole(role, record.withDeclined(record.roundDigest())));
  }

  static TaskState apply(
      TaskState task, TaskEffect effect, @Nullable String message, boolean event, long now) {
    return switch (effect) {
      case null -> throw new IllegalArgumentException("effect");
      case TaskEffect.Lands lands -> task.withStatus(lands.to(), message, event, now);
      case TaskEffect.Stops stops ->
          task.withWork(w -> w.withStop(stops.stop().countedOn(task.placement().requests())))
              .withStanding(s -> s.withoutOwedStop(stops.stop().trigger()));
      case TaskEffect.ClearsStop _ -> task.lifted(now);
      case TaskEffect.Lifts _ -> task.lifted(now).withWork(w -> w.withTier(lowered(task)));
      case TaskEffect.Escalates _ -> task.lifted(now).withWork(w -> w.withTier(raised(task)));
      case TaskEffect.GatesPlan gates -> task.withGate(g -> g.withPlanGate(gates.gate()));
      case TaskEffect.Reports reports -> reported(task, reports.report());
      case TaskEffect.OpensTurn opens ->
          task.withWork(w ->
              w.withTurn(
                  task.work()
                      .turnOrNone()
                      .relayed(opens.step(), opens.digest(), opens.answered(), now)));
      case TaskEffect.ClosesTurn _ ->
          task.withWork(w -> w.withTurn(task.work().turnOrNone().closed(now)));
      case TaskEffect.RestoresTurn restores -> task.withWork(w -> w.withTurn(restores.before()));
      case TaskEffect.Deploys deploys ->
          task.withWork(
              w -> w.withDeployment(deploys.step().applyTo(task.work().deploymentOrNone(), now)));
      case TaskEffect.RestartsSession _ ->
          task.withWork(w -> w.withSession(Session.startedOver(task.work().session())));
      case TaskEffect.TrustsGit trusts -> task.withGate(g -> g.withGitTrust(trusts.trust()));
      case TaskEffect.ParksGit parks ->
          task.withGate(g ->
              g.withGitTrust(
                  Objects.requireNonNull(task.gate().gitTrust()).withChanged(parks.changed())));
      case TaskEffect.JoinsGit joins ->
          task.withGate(g ->
              g.withGitTrust(
                  Objects.requireNonNull(task.gate().gitTrust()).including(joins.added())));
      case TaskEffect.AsksRepo asks -> task.withWork(w -> w.withRepoRequest(asks.project()));
      case TaskEffect.DropsRepoRequest _ -> task.withWork(w -> w.withRepoRequest(null));
      case TaskEffect.AttachesRepo attaches -> task.withRepo(attaches.repo());
      case TaskEffect.Places places -> placed(task, places);
      case TaskEffect.LeavesRepo leaves -> task.withRepos(r -> r.withoutRepo(leaves.project()));
      case TaskEffect.Written written -> Writing.apply(task, written);
      case TaskEffect.LinksRequests links -> linked(task, links, now);
      case TaskEffect.MergesRequest merges ->
          task.withRepos(r -> r.withMerged(merges.project(), merges.merged()));
      case TaskEffect.MergesRequestByHost merges ->
          task.withRepos(r -> r.withMergedByHost(merges.project()));
      case TaskEffect.ResetsChecks _ -> task.withChecks(Checks::withChecksReset);
      case TaskEffect.ResetsApproval _ -> task.withRound(r -> r.withApproved(null));
      case TaskEffect.ResetsInfra _ -> task.withChecks(c -> c.withInfraRetries(List.of()));
      case TaskEffect.NotesMaster notes ->
          task.withWork(w -> w.withMaster(notes.note().applyTo(task.work().arbiterOrNone())));
      case TaskEffect.OpensCheckerRead opens ->
          task.withWork(w ->
              w.withRole(
                  opens.role(), task.work().roleOrNone(opens.role()).withReading(opens.step())));
      case TaskEffect.ClosesCheckerRead closes ->
          task.withWork(w ->
              w.withRole(closes.role(), task.work().roleOrNone(closes.role()).withReading("")));
      case TaskEffect.PassesChecker passes ->
          task.withWork(w ->
              w.withRole(
                  passes.role(), task.work().roleOrNone(passes.role()).withPassed(passes.sha())));
      case TaskEffect.SendsCheckerRound sends ->
          task.withWork(w ->
              w.withRole(
                  sends.role(),
                  task.work().roleOrNone(sends.role()).withRound(sends.digest(), sends.rows())));
      case TaskEffect.DeclinesRound declines ->
          declined(task, declines.role(), message, event, now);
      case TaskEffect.SeesHead sees -> task.withChecks(c -> c.withHead(sees.tip()));
      case TaskEffect.ReadsChecks reads ->
          task.withChecks(c -> c.withChecksRead(reads.hostStatus(), reads.tip()));
      case TaskEffect.FailsToReadChecks fails ->
          task.withChecks(c -> c.withChecksUnread(fails.read()));
      case TaskEffect.ReadsApproval reads -> task.withRound(r -> r.withApproved(reads.approved()));
      case TaskEffect.ArmsInfra arms ->
          task.withChecks(c ->
              c.withInfraRetries(
                  joined(
                      InfraRetry.sentSince(
                          task.checks().infraRetries(), task.round().trailOrNone()),
                      arms.retry())));
      case TaskEffect.ClearsInfra clears ->
          task.withChecks(c -> c.withInfraRetries(clears.all() ? List.of() : sent(task)));
      case TaskEffect.SendsInfra sends ->
          task.withChecks(c -> c.withInfraRetries(joined(sent(task), sends.retry().sentAt(now))));
      case TaskEffect.DisarmsInfra _ -> task.withChecks(c -> c.withInfraRetries(sent(task)));
      case TaskEffect.Signs signs ->
          task.withWork(w -> w.withSession(signs.sign().applyTo(task.work().session(), now)));
    };
  }
}
