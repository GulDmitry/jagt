package dev.jagt.orchestrator.guard;

import dev.jagt.orchestrator.guard.check.CommandCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * The Bash call of a session, judged once by every guard that reads one: the agent type on the
 * first line, the command after it. The reviewer's read-only guard applies to that agent alone.
 * Every refusal is reported, one reason per line.
 */
final class BashCall implements CommandCheck {

  private static final String REVIEWER = "jagt-reviewer";

  private final List<CommandCheck> everyone;
  private final CommandCheck reviewer;

  BashCall(List<CommandCheck> everyone, CommandCheck reviewer) {
    this.everyone = everyone;
    this.reviewer = reviewer;
  }

  @Override
  public Verdict judge(String input) {
    int end = input.indexOf('\n');
    String agent = end < 0 ? input : input.substring(0, end);
    String command = end < 0 ? "" : input.substring(end + 1);
    List<String> reasons =
        Stream.concat(everyone.stream(), REVIEWER.equals(agent) ? Stream.of(reviewer) : Stream.of())
            .map(guard -> guard.judge(command))
            .filter(Verdict.Refused.class::isInstance)
            .map(refused -> ((Verdict.Refused) refused).reason())
            .toList();
    return reasons.isEmpty() ? Verdict.pass() : Verdict.refuse(String.join("\n", reasons));
  }
}
