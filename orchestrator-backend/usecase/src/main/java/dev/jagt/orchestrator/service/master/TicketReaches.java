package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.service.ConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TicketReaches {

  private final ChargedReviews reviews;
  private final ConfigService config;

  public TicketReach now() {
    return new TicketReach(
        reviews.loadsMcpServer(), config.load().tracker().criteriaFieldOrBlank());
  }
}
