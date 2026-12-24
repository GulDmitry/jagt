package dev.jagt.orchestrator.flow.view;

import dev.jagt.orchestrator.flow.CheckerPhase;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import lombok.With;

/**
 * What the last review round left behind: what the agent said about it, whether replies it drafted
 * are still waiting, whether the Master has yet to read it, and where the Master still stands in
 * for the human on it. All decide the human's next move, and none is in {@link TaskStatus}. {@code
 * requestless} is that the work stands pushed where no request is opened. {@code file} is the
 * replies file the session drafted. {@code reach} is what the configuration lets jagt offer.
 */
public record RoundState(
    AgentReport report,
    boolean draftedReplies,
    @With boolean arbiterReading,
    @With Arbiter.Profile arbiter,
    @With Map<String, CheckerPhase> checkers,
    @With boolean requestless,
    @With DraftedFile file,
    @With Facts.Reach reach) {

  public static final RoundState NONE = of(AgentReport.PLAIN, false);

  public static RoundState of(AgentReport report, boolean draftedReplies) {
    return new RoundState(
        report,
        draftedReplies,
        false,
        Arbiter.Profile.OFF,
        Map.of(),
        false,
        DraftedFile.NONE,
        Facts.Reach.defaults());
  }

  /**
   * The replies file a session drafted: when it was last written, 0 where none stands, and the
   * replies a human may post from the board.
   */
  public record DraftedFile(long writtenAt, List<DraftedBlock> blocks) {

    public static final DraftedFile NONE = new DraftedFile(0, List.of());
  }

  /**
   * One drafted reply a human may post from the board: the thread's note number, who wrote the note
   * it answers, and the reply the box starts with.
   */
  public record DraftedBlock(String note, String author, String reply) {}
}
