package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.RoleTurnEndNote;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MasterTurnEndNote implements RoleTurnEndNote {

  private final ConfigService configService;

  @Override
  public Optional<String> noteFor(TaskState task) {
    if (!StandInStatuses.headedForTheArbiter(task.standing().status())
        || !configService.load().arbiter().running()) {
      return Optional.empty();
    }
    if (MasterPhase.of(task) == MasterPhase.LEFT) {
      return Optional.of("→ your move · the Master left this to you");
    }
    return Optional.of(
        StageStatuses.awaitingVerification(task.standing().status())
            ? "→ verification runs first · the Master reads the round once it passes"
            : "→ with the Master for review · its verdict arrives here");
  }
}
