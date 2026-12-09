package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
    return task.withReport(report).withMaster(task.work().arbiterOrNone().withUnanswered(""));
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
          ? task.withReviewRound(links.url(), now)
          : task.withMrUrl(links.url(), now);
    }
    return links.newRound()
        ? task.withReviewRound(links.byProject(), now)
        : task.withMrUrls(links.byProject(), now);
  }

  private static TaskState declined(
      TaskState task, String role, @Nullable String message, boolean event, long now) {
    TaskState landed = task.withStatus(TaskStatus.DEPLOYED, message, event, now);
    RoleRecord record = landed.work().roleOrNone(role);
    return landed.withRole(role, record.withDeclined(record.roundDigest()));
  }

  static TaskState apply(
      TaskState task, TaskEffect effect, @Nullable String message, boolean event, long now) {
    return switch (effect) {
      case null -> throw new IllegalArgumentException("effect");
      case TaskEffect.Lands lands -> task.withStatus(lands.to(), message, event, now);
      case TaskEffect.Stops stops ->
          task.withStop(stops.stop().countedOn(task.placement().requests()));
      case TaskEffect.ClearsStop _ -> task.lifted(now);
      case TaskEffect.Lifts _ -> task.lifted(now).withTier(lowered(task));
      case TaskEffect.Escalates _ -> task.lifted(now).withTier(raised(task));
      case TaskEffect.GatesPlan gates -> task.withPlanGate(gates.gate());
      case TaskEffect.Reports reports -> reported(task, reports.report());
      case TaskEffect.OpensTurn opens ->
          task.withTurn(
              task.work()
                  .turnOrNone()
                  .relayed(opens.step(), opens.digest(), opens.answered(), now));
      case TaskEffect.ClosesTurn _ -> task.withTurn(task.work().turnOrNone().closed(now));
      case TaskEffect.RestoresTurn restores -> task.withTurn(restores.before());
      case TaskEffect.Deploys deploys ->
          task.withDeployment(deploys.step().applyTo(task.work().deploymentOrNone(), now));
      case TaskEffect.RestartsSession _ ->
          task.withSession(Session.startedOver(task.work().session()));
      case TaskEffect.TrustsGit trusts -> task.withGitTrust(trusts.trust());
      case TaskEffect.ParksGit parks ->
          task.withGitTrust(
              Objects.requireNonNull(task.gate().gitTrust()).withChanged(parks.changed()));
      case TaskEffect.JoinsGit joins ->
          task.withGitTrust(
              Objects.requireNonNull(task.gate().gitTrust()).including(joins.added()));
      case TaskEffect.AsksRepo asks -> task.withRepoRequest(asks.project());
      case TaskEffect.DropsRepoRequest _ -> task.withRepoRequest(null);
      case TaskEffect.AttachesRepo attaches -> task.withRepo(attaches.repo());
      case TaskEffect.Places places -> task.placedIn(places.repos(), places.baseBranch());
      case TaskEffect.LeavesRepo leaves -> task.withoutRepo(leaves.project());
      case TaskEffect.LinksRequests links -> linked(task, links, now);
      case TaskEffect.MergesRequest merges -> task.withMerged(merges.project(), merges.merged());
      case TaskEffect.MergesRequestByHost merges -> task.withMergedByHost(merges.project());
      case TaskEffect.ResetsChecks _ -> task.withChecksReset();
      case TaskEffect.ResetsApproval _ -> task.withApproved(null);
      case TaskEffect.ResetsInfra _ -> task.withInfraRetries(List.of());
      case TaskEffect.NotesMaster notes ->
          task.withMaster(notes.note().applyTo(task.work().arbiterOrNone()));
      case TaskEffect.OpensCheckerRead opens ->
          task.withRole(
              opens.role(), task.work().roleOrNone(opens.role()).withReading(opens.step()));
      case TaskEffect.ClosesCheckerRead closes ->
          task.withRole(closes.role(), task.work().roleOrNone(closes.role()).withReading(""));
      case TaskEffect.PassesChecker passes ->
          task.withRole(
              passes.role(), task.work().roleOrNone(passes.role()).withPassed(passes.sha()));
      case TaskEffect.SendsCheckerRound sends ->
          task.withRole(
              sends.role(),
              task.work().roleOrNone(sends.role()).withRound(sends.digest(), sends.rows()));
      case TaskEffect.DeclinesRound declines ->
          declined(task, declines.role(), message, event, now);
      case TaskEffect.SeesHead sees -> task.withHead(sees.tip());
      case TaskEffect.ReadsChecks reads -> task.withChecksRead(reads.hostStatus(), reads.tip());
      case TaskEffect.FailsToReadChecks fails -> task.withChecksUnread(fails.read());
      case TaskEffect.ReadsApproval reads -> task.withApproved(reads.approved());
      case TaskEffect.ArmsInfra arms ->
          task.withInfraRetries(
              joined(
                  InfraRetry.sentSince(task.checks().infraRetries(), task.round().trailOrNone()),
                  arms.retry()));
      case TaskEffect.ClearsInfra clears ->
          task.withInfraRetries(clears.all() ? List.of() : sent(task));
      case TaskEffect.SendsInfra sends ->
          task.withInfraRetries(joined(sent(task), sends.retry().sentAt(now)));
      case TaskEffect.DisarmsInfra _ -> task.withInfraRetries(sent(task));
      case TaskEffect.Signs signs ->
          task.withSession(signs.sign().applyTo(task.work().session(), now));
    };
  }
}
