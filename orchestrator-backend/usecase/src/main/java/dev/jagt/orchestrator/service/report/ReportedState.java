package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.flow.FlowReports;
import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.Reported;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.protocol.plan.PlanProbes;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.repo.ForeignLinks;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** How a report reshapes the task it lands on. */
final class ReportedState {

  private final StateService stateService;
  private final FlowReports flow;
  private final HandBack handBack;

  ReportedState(StateService stateService, FlowReports flow, HandBack handBack) {
    this.stateService = stateService;
    this.flow = flow;
    this.handBack = handBack;
  }

  TaskState recorded(
      TaskStatus was,
      TaskState next,
      @Nullable String url,
      Map<String, String> requestsByProject,
      Reported said,
      boolean closesTurn) {
    return closed(
            signed(
                stateService
                    .reducer()
                    .repos()
                    .repoAsked(
                        planned(was, linked(was, next, url, requestsByProject)),
                        said.blocked().needsProject())
                    .withGate(g -> g.judged(said.switches()))
                    .withChecks(c -> c.withUnverified(said.blocked().unverified()))),
            closesTurn)
        .withRound(r -> r.answeredBy(closesTurn ? said.detail() : null));
  }

  /**
   * A ship whose every link is foreign is a missed one: the report lands on the status the task
   * already holds.
   */
  Reported withoutForeignLinks(Reported said, TaskState task) {
    ForeignLinks.Judged judged = ForeignLinks.judge(task, said.requests(), said.link());
    if (judged.foreign().isEmpty()) {
      return said;
    }
    boolean missedShip = ReportLandings.missedShip(said.status(), judged.refusedAll());
    if (missedShip && !flow.reportable(task.standing().status(), task.standing().status())) {
      throw Refusal.byState(
          "jagt refuses this report: "
              + judged.foreign().getFirst().url()
              + " is not under the repository's remote, so no request was linked and the task stays"
              + " "
              + task.standing().status()
              + ".");
    }
    TaskStatus stays =
        ReportLandings.landing(said.status(), task.standing().status(), judged.refusedAll());
    return new Reported(
        stays,
        said.claimed(),
        said.detail(),
        judged.url(),
        judged.byProject(),
        said.noPlan(),
        said.blocked(),
        said.switches());
  }

  private TaskState signed(TaskState next) {
    return stateService
        .reducer()
        .turns()
        .signed(next, new SessionSign.Reported(), next.standing().lastActiveAt());
  }

  private TaskState closed(TaskState next, boolean closesTurn) {
    if (!closesTurn) {
      return next;
    }
    return stateService.reducer().turns().turnClosed(next, next.standing().lastActiveAt());
  }

  private TaskState linked(
      TaskStatus was, TaskState next, @Nullable String url, Map<String, String> requestsByProject) {
    if (url == null) {
      return next;
    }
    // Repeating CI_POLLING on the request already carried is the same round.
    boolean sameRound =
        HandOverStatuses.outForReview(was)
            && (requestsByProject.isEmpty()
                ? url.equals(next.placement().mrUrl())
                : requestsByProject.entrySet().stream()
                    .allMatch(request ->
                        next.placement()
                            .reviewRequestOf(request.getKey())
                            .filter(request.getValue()::equals)
                            .isPresent()));
    boolean newRound = HandOverStatuses.outForReview(next.standing().status()) && !sameRound;
    long now = next.standing().lastActiveAt();
    return stateService
        .reducer()
        .standing()
        .relinked(
            stateService
                .reducer()
                .hosts()
                .requestLinked(next, requestsByProject, url, newRound, now),
            now);
  }

  /** Read as the plan is put up, not after: what VERIFYING runs is what was ratified. */
  private TaskState planned(TaskStatus was, TaskState next) {
    if (StageStatuses.holdsPlan(was) || !StageStatuses.holdsPlan(next.standing().status())) {
      return next;
    }
    PlanProbes.Read read = handBack.planProbes(next);
    if (!read.violations().isEmpty()) {
      throw new IllegalArgumentException(Message.refusal(read.violations()));
    }
    List<PartRun> parts = handBack.planParts(next);
    return next.withGate(g -> g.withProbes(read.probes()).withParts(parts));
  }
}
