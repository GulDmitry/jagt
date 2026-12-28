package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What a tracker write may call beyond the reads of every call: of the one server named for the
 * tracker, a tool whose name holds the word comment or transition, and no other write.
 */
final class TrackerWriteFence {

  private static final Set<String> LET_THROUGH =
      Set.of("add", "comment", "create", "post", "transition");

  private static final List<String> NAMES =
      List.of("*comment*", "*Comment*", "*transition*", "*Transition*");

  private TrackerWriteFence() {}

  /**
   * The write verbs a call of this kind is refused by name, behind its allow-list; a delivery is
   * refused none, its owner listing the servers that act.
   */
  static List<String> refusedFor(AssistantCallKind kind, List<String> writes) {
    if (kind == AssistantCallKind.CHANNEL_DELIVERY) {
      return List.of();
    }
    return kind == AssistantCallKind.TRACKER_WRITE ? withoutCommentAndTransition(writes) : writes;
  }

  /**
   * The refusals of {@code writes} but the verbs a comment or a transition tool starts with; a tool
   * no allow rule names stays refused whatever its verb.
   */
  private static List<String> withoutCommentAndTransition(List<String> writes) {
    return writes.stream()
        .filter(glob ->
            !LET_THROUGH.contains(
                glob.substring("mcp__*__".length())
                    .replaceAll("[*_-]", "")
                    .toLowerCase(Locale.ROOT)))
        .toList();
  }

  /** The tools of {@code server}, as the CLI names them, a tracker write is let call. */
  static List<String> allowedOf(String server) {
    String prefix = "mcp__" + server.replaceAll("[^A-Za-z0-9_-]", "_") + "__";
    return NAMES.stream().map(name -> prefix + name).toList();
  }
}
