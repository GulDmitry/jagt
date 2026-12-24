package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.command.GlobalCommand;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class WithholdCommand implements GlobalCommand {

  private static final String RELEASE = "release";

  private final TaskWithholding withholding;

  @Override
  public String id() {
    return "withhold";
  }

  @Override
  public int rank() {
    return 130;
  }

  @Override
  public String hint() {
    return "keep an action, deploy first, from one task until you release it";
  }

  @Override
  public List<String> usage() {
    return List.of("withhold <task> [action]", "withhold release <task> [action]");
  }

  @Override
  public Optional<String> whyNotTheArbiter() {
    return Optional.of("only a human keeps an action from the arbiter");
  }

  @Override
  public String run(String tail) {
    String line = tail.strip();
    boolean release = RELEASE.equals(line) || line.startsWith(RELEASE + " ");
    String[] words = (release ? line.substring(RELEASE.length()) : line).strip().split("\\s+", 2);
    if (words[0].isBlank()) {
      throw new IllegalArgumentException("usage: withhold [release] <task> [action]");
    }
    String action = words.length > 1 ? words[1] : "";
    return release ? withholding.release(words[0], action) : withholding.withhold(words[0], action);
  }
}
