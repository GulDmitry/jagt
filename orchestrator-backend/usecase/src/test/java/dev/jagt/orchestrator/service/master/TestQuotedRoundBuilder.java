package dev.jagt.orchestrator.service.master;

import java.util.List;
import lombok.With;

@With
public record TestQuotedRoundBuilder(
    String request, String ticket, String diff, String decided, List<String> said, String notes) {

  public static TestQuotedRoundBuilder quotedRound() {
    return new TestQuotedRoundBuilder("", "", "", "", List.of(), "");
  }

  public QuotedRound build() {
    return new QuotedRound(request, ticket, diff, decided, said, notes);
  }
}
