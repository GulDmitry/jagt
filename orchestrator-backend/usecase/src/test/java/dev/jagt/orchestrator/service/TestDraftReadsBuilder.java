package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionHosting;
import lombok.With;

@With
public record TestDraftReadsBuilder() {

  public static TestDraftReadsBuilder draftReads() {
    return new TestDraftReadsBuilder();
  }

  public DraftReads build(ConfigService config, SessionHosting hosting) {
    return new DraftReads(config, hosting);
  }
}
