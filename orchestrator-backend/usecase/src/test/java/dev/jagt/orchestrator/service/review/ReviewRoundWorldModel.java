package dev.jagt.orchestrator.service.review;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

record ReviewRoundWorldModel(
    ReviewReader reader,
    CodeHost host,
    ReachLedger ledger,
    ReviewRound round,
    Answer<ReviewFacts> quietRound) {

  static ReviewRoundWorldModel of() {
    ReviewReader reader = mock(ReviewReader.class);
    CodeHost host = mock(CodeHost.class);
    ReachLedger ledger = new ReachLedger();
    Answer<ReviewFacts> quietRound =
        new Answer<>(
            Optional.of(
                new ReviewFacts(
                    new ReviewFacts.Request(true, false, false, false, 7),
                    new ReviewFacts.Pipeline("success", "", ""),
                    new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
            TokenUsage.NONE);
    when(reader.read("ABC-1", "http://mr/1")).thenReturn(quietRound);
    when(host.openThreads("proj", "http://mr/1")).thenReturn(new Reading.Read<>(OpenThreads.NONE));
    return new ReviewRoundWorldModel(
        reader, host, ledger, new ReviewRound(reader, host, ledger), quietRound);
  }
}
