package dev.jagt.orchestrator.service.git;

import java.util.List;

/** The task commits jagt's own deploy merged into a deploy branch: the task's, never a base's. */
public record OwnTips(List<String> tips) {

  public OwnTips {
    tips = List.copyOf(tips);
  }

  public static OwnTips none() {
    return new OwnTips(List.of());
  }

  List<String> exclusions() {
    return tips.stream().map(tip -> "^" + tip).toList();
  }
}
