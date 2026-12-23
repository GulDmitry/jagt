package dev.jagt.orchestrator.job.codereview.request;

import dev.jagt.orchestrator.port.ShipReadiness;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A ship goes where the ledger of the task's own change holds its read and no request the task
 * holds owes a draft on a thread the host still shows open. The host is asked only for a request
 * whose ledger holds an unanswered draft; a read the host fails holds nothing.
 */
@Component
@RequiredArgsConstructor
public class LedgerShipReadiness implements ShipReadiness {

  private final ReviewLedger ledger;
  private final RequestNotes notes;

  @Override
  public boolean mayShip(String taskId, String diffKey) {
    RequestLedger tree = ledger.request(RequestLedger.treeKey(taskId));
    return tree.shipMayGo(diffKey, open(tree))
        && ledger.requests().stream()
            .filter(held -> taskId.equals(held.taskId()) && !held.ended())
            .allMatch(held -> held.owed(open(held)).isEmpty());
  }

  private Set<String> open(RequestLedger held) {
    if (held.unanswered().isEmpty()) {
      return Set.of();
    }
    Answer<List<RequestNote>> read = notes.notes(held.project(), held.url());
    if (read.facts().isEmpty()) {
      return Set.of();
    }
    Map<String, RequestNote> newest = new LinkedHashMap<>();
    read.facts().get().forEach(note -> newest.put(note.thread(), note));
    return newest.entrySet().stream()
        .filter(thread -> thread.getValue().resolution() != Resolution.RESOLVED)
        .map(Map.Entry::getKey)
        .collect(Collectors.toSet());
  }
}
