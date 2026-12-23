package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.assistant.ReadVerbs;
import java.util.List;

final class RoundReadTools {

  /**
   * The CLI's coarse allow: the programs of {@link ReadVerbs}. Which subcommand and option runs is
   * jagt's read gate alone.
   */
  static final List<String> SHELL =
      ReadVerbs.programs().stream().sorted().map(program -> program + "*").toList();

  /** The one file a round's read never opens, by a shell or a file tool. */
  static final List<String> REFUSED_SHELL = List.of("*review_replies.md*");

  static final List<String> REFUSED_READ = List.of("**/review_replies.md");

  private RoundReadTools() {}
}
