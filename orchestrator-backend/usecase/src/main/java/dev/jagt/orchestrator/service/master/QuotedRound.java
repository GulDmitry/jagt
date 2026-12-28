package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.text.Outside;
import java.util.List;

/** What jagt read for a round once, quoted to every role: the human's request before the ticket. */
record QuotedRound(
    String request, String ticket, String diff, String decided, List<String> said, String notes) {

  QuotedRound withDiff(String other) {
    return new QuotedRound(request, ticket, other, decided, said, notes);
  }

  String asked(String heading, String unread) {
    return (request.isBlank()
            ? ""
            : "The request, task_request.md, the human's words:\n"
                + Outside.fence("request", request)
                + "\n")
        + (ticket.isBlank() ? unread : heading + Outside.fence("ticket", ticket) + "\n");
  }
}
