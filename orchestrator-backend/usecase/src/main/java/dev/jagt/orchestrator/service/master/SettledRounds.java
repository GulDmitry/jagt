package dev.jagt.orchestrator.service.master;

import java.util.List;

/**
 * {@code answers}: the tree each answer was given over and its question, oldest first. {@code
 * notDue}: the ship cause last logged for the task, blank where none stands.
 */
record SettledRounds(List<SettledRound> rounds, List<String> answers, String notDue) {

  static final SettledRounds NONE = new SettledRounds(List.of(), List.of(), "");

  SettledRounds {
    notDue = notDue == null ? "" : notDue;
  }

  SettledRounds withRounds(List<SettledRound> rounds) {
    return new SettledRounds(rounds, answers, notDue);
  }

  SettledRounds withAnswers(List<String> answers) {
    return new SettledRounds(rounds, answers, notDue);
  }

  SettledRounds withNotDue(String notDue) {
    return new SettledRounds(rounds, answers, notDue);
  }
}
