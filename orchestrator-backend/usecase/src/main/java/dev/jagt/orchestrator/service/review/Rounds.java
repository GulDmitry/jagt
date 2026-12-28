package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.port.codehost.RequestlessShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.reach.SessionHold;
import dev.jagt.orchestrator.service.stop.PhaseProfiles;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a task's last round left behind. */
@Component
@RequiredArgsConstructor
public class Rounds implements PhaseProfiles {

  private final ConfigService configService;
  private final RequestlessShip requestless;
  private final ReachOffers offers;
  private final SessionHold hold;
  private final Checkers checkers;

  public RoundState of(TaskState task) {
    return of(task, configService.load());
  }

  /**
   * Where the Master read the round in front or left the task to the human, nothing of it stands in
   * any more.
   */
  public RoundState of(TaskState task, ConfigFile config) {
    Arbiter.Profile arbiter = config.arbiter().profile().at(task);
    boolean drafted = DraftFiles.pending(task, task.standing().status(), config.codeReview());
    return RoundState.of(task.standing().report(), drafted)
        .withFile(
            drafted
                ? new RoundState.DraftedFile(DraftFiles.writtenAt(task), DraftBlocks.postable(task))
                : RoundState.DraftedFile.NONE)
        .withArbiter(arbiter)
        .withArbiterReading(arbiter.reads(task.standing().status()))
        .withCheckers(checkers.of(task))
        .withRequestless(requestless.stands(task))
        .withReach(
            offers
                .facts(task)
                .withRequireApproval(config.deploy().requireApprovalOrDefault())
                .withUndeployable(DeployTargets.undeployable(task, config.projects()))
                .withSessionHeld(hold.held(task)));
  }

  @Override
  public Arbiter.Profile at(TaskState task) {
    return of(task).arbiter();
  }

  /** The Master runs and has read the plan or round in front. */
  public boolean judged(TaskState task) {
    return configService.load().arbiter().profile().reading(task);
  }
}
