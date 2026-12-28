package dev.jagt.orchestrator.task.instruction;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import java.util.ArrayList;
import java.util.List;

/**
 * Every instruction a task's session was given, oldest first: the one source the context file is
 * rendered from. An instruction still owed is replaced only by a standing one, and an added one
 * never.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Instructions(
    @JsonProperty("instructions") @JsonInclude(JsonInclude.Include.NON_EMPTY)
        List<Instruction> entries) {

  /** How many replaced instructions stay, as a trace. */
  public static final int MAX_REPLACED = 20;

  public Instructions {
    entries = entries == null ? List.of() : List.copyOf(entries);
  }

  public static Instructions none() {
    return new Instructions(List.of());
  }

  public Instructions added(String text, Placement placement, long at) {
    int seq = entries.stream().mapToInt(Instruction::seq).max().orElse(0) + 1;
    List<Instruction> kept = new ArrayList<>();
    for (Instruction held : entries) {
      kept.add(replacedBy(held, placement) ? held.supersededBy(seq, at) : held);
    }
    kept.add(new Instruction(seq, text, placement, new Delivery.Written(at)));
    return new Instructions(trimmed(kept));
  }

  /** What the session was told to read: every instruction written now stands read. */
  public Instructions told(long at) {
    return moved(Delivery.Written.class, new Delivery.Read(at));
  }

  /** What the session reported on: every instruction read now stands taken. */
  public Instructions taken(long at) {
    return moved(Delivery.Read.class, new Delivery.Taken(at));
  }

  /** What the context file holds, in order: the standing one first, then what was added. */
  @JsonIgnore
  public List<Instruction> standing() {
    return entries.stream().filter(Instruction::live).toList();
  }

  @JsonIgnore
  public boolean unread() {
    return entries.stream().anyMatch(held -> held.delivery() instanceof Delivery.Written);
  }

  @JsonIgnore
  public boolean owed() {
    return entries.stream().anyMatch(Instruction::owed);
  }

  private static boolean replacedBy(Instruction held, Placement placement) {
    if (!held.live()) {
      return false;
    }
    return placement == Placement.STANDING
        ? held.placement() == Placement.STANDING || !held.owed()
        : held.placement() == Placement.ADDED && !held.owed();
  }

  private Instructions moved(Class<? extends Delivery> from, Delivery to) {
    return new Instructions(
        entries.stream()
            .map(held -> from.isInstance(held.delivery()) ? held.with(to) : held)
            .toList());
  }

  private static List<Instruction> trimmed(List<Instruction> all) {
    List<Instruction> replaced = all.stream().filter(held -> !held.live()).toList();
    List<Instruction> dropped = replaced.subList(0, Math.max(0, replaced.size() - MAX_REPLACED));
    return all.stream().filter(held -> !dropped.contains(held)).toList();
  }
}
