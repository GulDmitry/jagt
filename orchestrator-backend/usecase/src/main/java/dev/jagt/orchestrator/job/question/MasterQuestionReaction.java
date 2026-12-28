package dev.jagt.orchestrator.job.question;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Turn;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** The Master's reaction to the question a task stands on. */
@Service
@RequiredArgsConstructor
public class MasterQuestionReaction {

  private final TaskTurns turns;

  /** The reaction to {@code task}'s question, the Master having answered {@code answersGiven}. */
  public Reaction of(TaskState task, ConfigFile.ArbiterConfig config, int answersGiven) {
    boolean waitsOnTheMaster =
        Move.asking(task.standing().status(), task.standing().report())
            && turns.next(task, config.profile()) == Turn.Holder.Fixed.ARBITER;
    return MasterReaction.react(
        Heard.ASKED,
        Stage.of(task),
        Holder.of(task, config),
        new Standing(
            task.work().arbiterOrNone().unanswered().equals(TurnMarks.asked(task)),
            waitsOnTheMaster,
            false,
            Withheld.of(task, config),
            answersGiven));
  }
}
