package dev.jagt.orchestrator.command;

import dev.jagt.orchestrator.flow.view.TaskView;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Where a verb sits on a surface and when it is listed. */
public interface CommandPlacement {

  /**
   * The typed verb and the wire id, one string so a console line and a request cannot drift apart.
   */
  String id();

  /** Where the verb sorts among every verb, task actions included: most-used lowest. */
  int rank();

  /** What a human types. Lines after the first are modifiers, shown under it as they are given. */
  default List<String> usage() {
    return List.of(id());
  }

  /** A text report to open, rather than a sentence to log. */
  default boolean report() {
    return false;
  }

  /**
   * The answer is about ONE task, so a surface with cards puts it on the card rather than in the
   * bar.
   */
  default boolean aboutOneTask() {
    return false;
  }

  /** False while the verb has nothing to do, so no surface lists it. */
  default boolean available() {
    return true;
  }

  /** A report the card of {@code task} offers, so no surface keeps a list of when to show it. */
  default boolean offeredOn(TaskView task) {
    return false;
  }

  /**
   * The part of a surface the verb belongs to, or null: what typed alone hands over to, or the tab
   * a report feeds.
   */
  default @Nullable String part() {
    return null;
  }
}
