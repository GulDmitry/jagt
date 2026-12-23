package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import dev.jagt.orchestrator.task.ticket.TicketScreen.Kind;
import java.util.Optional;
import java.util.regex.PatternSyntaxException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What {@code tracker.screen} lets intake take. The ticket's text is read only where a screen is
 * set, kept nowhere, and judged before any task or session exists for the item.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IntakeScreen {

  private final Assistants assistants;
  private final ConfigService configService;
  private final IntakeHistory history;

  /**
   * True where the item may not start now: refused and told once, or its text unread and asked
   * again next poll, since a screen that could not look must not wave an item through.
   */
  public boolean holdsBack(TicketFacts item) {
    TicketScreen screen = configService.load().tracker().screenOrEmpty();
    if (screen.isEmpty()) {
      return false;
    }
    Answer<TicketCopy> read = assistants.tracker().readTicketText(item.key());
    if (read.facts().isEmpty()) {
      log.atWarn()
          .setMessage("intake screen unread")
          .addKeyValue("ref", item.key())
          .addKeyValue("cause", "the assistant answered nothing")
          .addKeyValue("effect", "item skipped")
          .log();
      return true;
    }
    TicketCopy copy = read.facts().get();
    Optional<TicketScreen.Refusal> refusal = refusalOf(screen, copy);
    refusal.ifPresent(found -> history.refuse(item.key(), found));
    return refusal.isPresent();
  }

  private static Optional<TicketScreen.Refusal> refusalOf(TicketScreen screen, TicketCopy copy) {
    try {
      return screen.refusal(copy.text(), copy.attachmentTypes());
    } catch (PatternSyntaxException unusable) {
      log.atWarn()
          .setMessage("intake screen pattern unusable")
          .addKeyValue("value", unusable.getPattern())
          .addKeyValue("cause", unusable.getDescription())
          .addKeyValue("effect", "every item refused")
          .log();
      return Optional.of(new TicketScreen.Refusal(Kind.PATTERN_UNUSABLE, unusable.getPattern()));
    }
  }
}
