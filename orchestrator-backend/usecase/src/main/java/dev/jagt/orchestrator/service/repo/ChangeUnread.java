package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.task.repo.RepoChange;

/** Git could not say whether {@code project} holds a change. */
public final class ChangeUnread extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String project;

  public ChangeUnread(RepoChange.Unreadable unreadable) {
    super("git could not read " + unreadable.project().value() + ": " + unreadable.cause());
    project = unreadable.project().value();
  }

  public String project() {
    return project;
  }
}
