package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.terminal.EditorDriver;
import dev.jagt.orchestrator.port.terminal.TerminalDriver;
import dev.jagt.orchestrator.service.review.ReachOffers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The host pieces the machine has, read from the drivers it chose. */
@Component
@RequiredArgsConstructor
public class HostPresence implements ReachOffers.Presence {

  private final TerminalDriver terminal;
  private final EditorDriver editor;

  @Override
  public Facts.Host host() {
    return new Facts.Host(terminal.present(), editor.present());
  }
}
