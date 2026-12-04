package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.service.Causes;

/** Git could not say whether {@code project} holds a change. */
public final class ChangeUnread extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String project;

  public ChangeUnread(String project, IllegalStateException cause) {
    super(Causes.of(cause), cause);
    this.project = project;
  }

  public String project() {
    return project;
  }
}
