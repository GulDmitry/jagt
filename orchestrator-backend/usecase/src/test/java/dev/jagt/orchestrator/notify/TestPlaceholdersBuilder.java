package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;

import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.testing.FakeCodeHost;

public record TestPlaceholdersBuilder() {

  public static TestPlaceholdersBuilder placeholders() {
    return new TestPlaceholdersBuilder();
  }

  public Placeholders build(BoardUrl board, NextMove next) {
    return new Placeholders(board, next, fixedConfigService().build(), new FakeCodeHost());
  }
}
