package dev.jagt.orchestrator.adapter.replay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** One task's recorded turns in the order they opened, each with the moves that answered it. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class TurnScript {

  static final String LAUNCH = "launch";

  private final Deque<Group> groups;

  /** Moves before the task's first opened turn answer its launch. */
  public static TurnScript of(String task, List<RecordingLine> recording) {
    Deque<Group> groups = new ArrayDeque<>();
    for (RecordingLine line : recording) {
      if (line instanceof RecordingLine.Opened opened && opened.task().equals(task)) {
        groups.add(new Group(opened.step(), new ArrayList<>()));
      } else if (line instanceof RecordingLine.TurnAction move && move.task().equals(task)) {
        if (groups.isEmpty()) {
          groups.add(new Group(LAUNCH, new ArrayList<>()));
        }
        groups.getLast().moves().add(move);
      }
    }
    return new TurnScript(groups);
  }

  public List<RecordingLine.TurnAction> launched() {
    return !groups.isEmpty() && LAUNCH.equals(groups.getFirst().step())
        ? groups.removeFirst().moves()
        : List.of();
  }

  public Reply opened(String step) {
    Group next = groups.peekFirst();
    if (next == null) {
      return new Reply(List.of(), "turn opened at " + step + " with no recorded move");
    }
    if (!next.step().equals(step)) {
      return new Reply(
          List.of(),
          "recorded turn at " + next.step() + " never opened, the turn opened at " + step);
    }
    return new Reply(groups.removeFirst().moves(), "");
  }

  public boolean drained() {
    return groups.isEmpty();
  }

  private record Group(String step, List<RecordingLine.TurnAction> moves) {}

  /** {@code divergence} blank where the moves answer the turn. */
  public record Reply(List<RecordingLine.TurnAction> moves, String divergence) {

    public boolean diverged() {
      return !divergence.isBlank();
    }
  }
}
