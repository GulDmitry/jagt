package dev.jagt.orchestrator.service.master;

import java.util.List;

/** {@code answers}: the tree each answer was given over and its question, oldest first. */
record SettledRounds(List<SettledRound> rounds, List<String> answers) {

  static final SettledRounds NONE = new SettledRounds(List.of(), List.of());
}
