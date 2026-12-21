package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.UnansweredFindings;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What jagt reads for a Master read once; empty where what the human typed could not be read. */
@Service
@RequiredArgsConstructor
public class RoundQuotes {

  private final RoundFacts facts;
  private final MasterDecisions decisions;
  private final NamedTickets named;
  private final UnansweredFindings findings;

  Optional<QuotedRound> round(String taskId, TaskState task) {
    return facts
        .humanSaid(task)
        .map(said ->
            new QuotedRound(
                facts.request(task),
                facts.ticket(taskId).orElse(""),
                facts.diff(task),
                decisions.of(task),
                said,
                facts.notes(task)));
  }

  Optional<QuotedRound> plan(String taskId, TaskState task) {
    return facts
        .humanSaid(task)
        .map(said ->
            new QuotedRound(
                facts.request(task),
                facts.ticket(taskId).orElse(""),
                "",
                decisions.of(task),
                said,
                facts.notes(task)));
  }

  Optional<QuotedRound> question(TaskState task) {
    return facts
        .humanSaid(task)
        .map(said -> new QuotedRound("", "", "", decisions.of(task), said, ""));
  }

  List<NamedTickets.Fact> named(String taskId, String question) {
    return named.of(taskId, question);
  }

  Map<String, String> heads(TaskState task) {
    return facts.heads(task);
  }

  boolean preShipPending(String taskId) {
    return findings.awaiting(taskId).isPresent();
  }

  Optional<List<String>> paths(TaskState task) {
    return facts.paths(task);
  }

  Optional<String> ownDiff(TaskState task) {
    return facts.ownDiff(task);
  }

  String planFile(TaskState task) {
    return facts.plan(task);
  }
}
