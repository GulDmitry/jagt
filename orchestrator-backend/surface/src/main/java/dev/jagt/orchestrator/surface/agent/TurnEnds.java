package dev.jagt.orchestrator.surface.agent;

import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.service.turn.end.TurnEndVerdict;
import dev.jagt.orchestrator.service.turn.end.TurnEndVerdicts;
import dev.jagt.orchestrator.service.turn.end.TurnEnding;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** A turn end's verdict, in the words the CLI reads. */
@Service
@RequiredArgsConstructor
public class TurnEnds {

  private final AgentWords runtime;
  private final TurnEndVerdicts verdicts;

  public String answer(
      String taskId,
      @Nullable TaskState task,
      boolean sentOn,
      boolean pausedOnBgWork,
      @Nullable String turnText) {
    return switch (verdicts.of(taskId, task, new TurnEnding(sentOn, pausedOnBgWork, turnText))) {
      case null -> throw new IllegalArgumentException("verdicts.of");
      case TurnEndVerdict.Refuse refuse -> runtime.refusedTurnEnd(refuse.reason());
      case TurnEndVerdict.Tell tell -> runtime.toldTheHuman(tell.note());
      case TurnEndVerdict.Silent silent -> "";
    };
  }
}
