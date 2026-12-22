package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachHold;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Reads again the code host a needed lost reach stands for, so a ship held on it runs without any
 * other read through that host; a sign-in that holds ends the loss it was read for, whichever seam
 * lost it. Nothing is read while no such reach stands.
 */
@Service
@RequiredArgsConstructor
public class CodeHostReachProbe {

  private final Reach reach;
  private final ReachHold hold;
  private final StateService stateService;
  private final ChosenCodeHostSignIn signIn;

  public void readStanding() {
    reach.standing().stream()
        .filter(lost -> lost.scope().need() == ReachNeed.NEEDED)
        .forEach(lost ->
            hold.projectOf(lost, stateService.tasks().values())
                .ifPresent(project -> read(lost, project)));
  }

  private void read(ReachLost lost, String project) {
    if (signIn.signedIn(project, lost.host()).facts().isPresent()) {
      reach.reached(lost.scope().project(), lost.driver(), lost.host());
    }
  }
}
