package dev.jagt.orchestrator.task.instruction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One instruction a session owes; {@code seq} counts them on the task. A settled one that was
 * replaced keeps no text.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Instruction(int seq, String text, Placement placement, Delivery delivery) {

  /** {@code STANDING} replaces what stood; {@code ADDED} stands beside it until taken. */
  public enum Placement {
    STANDING,
    ADDED
  }

  public Instruction {
    text = text == null ? "" : text;
  }

  boolean owed() {
    return delivery instanceof Delivery.Written || delivery instanceof Delivery.Read;
  }

  boolean live() {
    return !(delivery instanceof Delivery.Superseded);
  }

  Instruction with(Delivery changed) {
    return new Instruction(seq, text, placement, changed);
  }

  Instruction supersededBy(int by, long at) {
    return new Instruction(seq, "", placement, new Delivery.Superseded(at, by));
  }
}
