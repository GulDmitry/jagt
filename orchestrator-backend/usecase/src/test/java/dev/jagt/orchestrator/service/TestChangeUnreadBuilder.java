package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.repo.ChangeUnread;
import lombok.With;

@With
public record TestChangeUnreadBuilder(String project) {

  public static TestChangeUnreadBuilder changeUnread() {
    return new TestChangeUnreadBuilder("web");
  }

  public ChangeUnread build() {
    return new ChangeUnread(TestRepoChangeBuilder.repoChange(project).unreadable());
  }
}
