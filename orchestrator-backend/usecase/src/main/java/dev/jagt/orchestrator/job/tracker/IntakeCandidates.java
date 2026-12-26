package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What the tracker says a machine may start. A search is a model's answer, so nothing it names is
 * taken on trust: every key is read back off the item itself and judged by the configured workflow,
 * and a key jagt already holds is never read at all.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IntakeCandidates {

  /**
   * Every candidate costs a read, so one poll buys a handful and whatever is left waits for the
   * next.
   */
  private static final int READS_PER_POLL = 5;

  private static final String DRIVER = "intake";

  private final Assistants assistants;
  private final TicketReader tickets;
  private final TrackerWorkflow workflow;
  private final Reach reach;

  /**
   * Empty where nobody got to ask; an empty list means the tracker answered and nothing is waiting.
   */
  public Optional<List<Ready>> waiting(Set<String> held) {
    Billed<List<String>> found = assistants.tracker().findCandidates(workflow.candidateQuery());
    settle(
        found.facts().isPresent(),
        found.reading() instanceof Reading.Refused<List<String>>,
        found.failure());
    if (found.facts().isEmpty()) {
      log.atWarn()
          .setMessage("intake search unreadable")
          .addKeyValue("tracker", workflow.id())
          .addKeyValue("cause", "the assistant answered nothing")
          .addKeyValue("effect", "poll skipped")
          .log();
      return Optional.empty();
    }
    List<Ready> ready = new ArrayList<>();
    int reads = 0;
    for (String key : found.facts().get()) {
      if (held.contains(key)) {
        continue;
      }
      if (!workflow.isItemKey(key)) {
        log.atWarn()
            .setMessage("intake search answered with a non-key")
            .addKeyValue("ref", key)
            .addKeyValue("effect", "key skipped")
            .log();
        continue;
      }
      if (reads == READS_PER_POLL) {
        break;
      }
      reads++;
      eligible(key).ifPresent(ready::add);
    }
    return Optional.of(List.copyOf(ready));
  }

  private Optional<Ready> eligible(String key) {
    Answer<TicketFacts> read = tickets.read(key);
    settle(read.facts().isPresent(), CredentialRejection.in(read.failure()), read.failure());
    Optional<TicketFacts> facts = read.facts().filter(TicketFacts::usable);
    if (facts.isEmpty()) {
      log.atWarn()
          .setMessage("intake read unusable")
          .addKeyValue("ref", key)
          .addKeyValue("cause", read.facts().isEmpty() ? "no answer" : "key, title or url missing")
          .addKeyValue("effect", "key skipped")
          .log();
      return Optional.empty();
    }
    TicketFacts item = facts.get();
    // A stage nobody could read is not a stage that fails to match, and starting work on the two
    // alike is
    // how an item gets picked up because its tracker was down.
    if (item.trackerStatus().isBlank()) {
      log.atWarn()
          .setMessage("intake stage unreadable")
          .addKeyValue("ref", key)
          .addKeyValue("cause", "status missing")
          .addKeyValue("effect", "key skipped")
          .log();
      return Optional.empty();
    }
    return workflow.startsWork(item)
        ? Optional.of(new Ready(item, read.usage()))
        : Optional.empty();
  }

  private void settle(boolean read, boolean refused, String failure) {
    if (read) {
      reach.reached(DRIVER, workflow.id());
    } else if (refused) {
      reach.lost(
          new ReachLost(
                  DRIVER,
                  workflow.id(),
                  List.of(),
                  Objects.requireNonNullElse(OneLine.clipped(failure), ""))
              .withNeed(ReachNeed.OPTIONAL));
    }
  }

  /** An item that may be started, and what learning that cost. */
  public record Ready(TicketFacts item, TokenUsage paid) {}
}
