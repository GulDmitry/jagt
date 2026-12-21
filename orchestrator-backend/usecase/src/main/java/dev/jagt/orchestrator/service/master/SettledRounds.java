package dev.jagt.orchestrator.service.master;

import java.util.List;

/**
 * {@code answers}: the tree each answer was given over and its question, oldest first. {@code
 * notDue}: the ship cause last logged for the task, blank where none stands. {@code reviewed}: the
 * commits each reviewed round read, oldest first.
 */
record SettledRounds(
    List<SettledRound> rounds, List<String> answers, String notDue, List<RoundHeads> reviewed) {

  static final SettledRounds NONE = new SettledRounds(List.of(), List.of(), "", List.of());

  SettledRounds {
    notDue = notDue == null ? "" : notDue;
    reviewed = reviewed == null ? List.of() : List.copyOf(reviewed);
  }

  SettledRounds withRounds(List<SettledRound> rounds) {
    return new SettledRounds(rounds, answers, notDue, reviewed);
  }

  SettledRounds withAnswers(List<String> answers) {
    return new SettledRounds(rounds, answers, notDue, reviewed);
  }

  SettledRounds withNotDue(String notDue) {
    return new SettledRounds(rounds, answers, notDue, reviewed);
  }

  SettledRounds withReviewed(List<RoundHeads> reviewed) {
    return new SettledRounds(rounds, answers, notDue, reviewed);
  }
}
