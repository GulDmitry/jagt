package dev.jagt.orchestrator.adapter.tracker;

import dev.jagt.orchestrator.adapter.tracker.MarkdownItems.Item;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.TrackerAssistant;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TrackerWrite;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Answers for the keys the configured file holds; any other reference goes to the assistant that
 * would have answered without it.
 */
@Component
@Primary
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "orchestrator.tracker.workflow", havingValue = FileWorkflow.ID)
public class FileTrackerAssistant implements TrackerAssistant {

  private static final String LINK = "file://";

  private final TrackerAssistant elsewhere;
  private final ConfigService configService;
  private final FileTrackerWrites writes;

  @Override
  public Billed<TicketFacts> readTicket(String ticketRef, List<String> corrections) {
    Optional<String> key = keyOf(ticketRef);
    if (key.isEmpty()) {
      return elsewhere.readTicket(ticketRef, corrections);
    }
    Path file = file();
    return items(file)
        .map(items ->
            MarkdownItems.find(items, key.get())
                .map(item -> fact(item, file))
                .orElseGet(() -> elsewhere.readTicket(ticketRef, corrections)))
        .orElseGet(Billed::unreadable);
  }

  @Override
  public Billed<TicketCopy> readTicketText(String ticketRef) {
    Optional<String> key = keyOf(ticketRef);
    if (key.isEmpty()) {
      return elsewhere.readTicketText(ticketRef);
    }
    return items(file())
        .map(items ->
            MarkdownItems.find(items, key.get())
                .map(item -> Billed.read(copy(item), TokenUsage.NONE))
                .orElseGet(() -> elsewhere.readTicketText(ticketRef)))
        .orElseGet(Billed::unreadable);
  }

  @Override
  public Billed<List<String>> findCandidates(String query) {
    return items(file())
        .map(items -> Billed.read(items.stream().map(Item::key).toList(), TokenUsage.NONE))
        .orElseGet(Billed::unreadable);
  }

  @Override
  public Answer<Boolean> write(String ticketRef, TrackerWrite write) {
    Optional<String> key = keyOf(ticketRef);
    if (key.isEmpty()) {
      return elsewhere.write(ticketRef, write);
    }
    return writes.write(key.get(), write).orElseGet(() -> elsewhere.write(ticketRef, write));
  }

  private static TicketCopy copy(Item item) {
    return new TicketCopy(item.text(), Turn.digestOf(item.text()));
  }

  private static boolean isKey(String ref) {
    return ref != null && MarkdownItems.KEY.matcher(ref.strip().toUpperCase(Locale.ROOT)).matches();
  }

  /** The item's key, named bare or by the {@code file://} link this file gives it. */
  private Optional<String> keyOf(String ref) {
    if (isKey(ref)) {
      return Optional.of(ref);
    }
    if (ref == null || !ref.startsWith(LINK)) {
      return Optional.empty();
    }
    String own = LINK + file() + "#";
    return ref.startsWith(own) && isKey(ref.substring(own.length()))
        ? Optional.of(ref.substring(own.length()))
        : Optional.empty();
  }

  private Path file() {
    return FileWorkflow.file(configService);
  }

  private static Billed<TicketFacts> fact(Item item, Path file) {
    TicketFacts facts =
        TicketFacts.defaults()
            .withExists(true)
            .withKey(item.key())
            .withTitle(item.title())
            .withTrackerStatus(item.status())
            .withUrl(LINK + file + "#" + item.key());
    return Billed.read(facts, TokenUsage.NONE);
  }

  private static Optional<List<Item>> items(Path file) {
    try {
      return Optional.of(MarkdownItems.parse(Files.readString(file)));
    } catch (IOException e) {
      log.atWarn()
          .setMessage("tracker file unreadable")
          .addKeyValue("path", file.toString())
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "read unavailable")
          .setCause(e)
          .log();
      return Optional.empty();
    }
  }
}
