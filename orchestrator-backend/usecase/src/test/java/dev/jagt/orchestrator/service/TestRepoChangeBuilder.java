package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.ProjectName;
import dev.jagt.orchestrator.task.repo.RepoChange;
import lombok.With;

@With
public record TestRepoChangeBuilder(
    String project,
    boolean trackedChanged,
    boolean untracked,
    boolean aheadOfTarget,
    boolean unpublished) {

  public static TestRepoChangeBuilder repoChange(String project) {
    return new TestRepoChangeBuilder(project, false, false, false, false);
  }

  public RepoChange.Read build() {
    return new RepoChange.Read(
        new ProjectName(project), trackedChanged, untracked, aheadOfTarget, unpublished);
  }

  public RepoChange.Unreadable unreadable() {
    return new RepoChange.Unreadable(new ProjectName(project), Observation.Cause.FAILED);
  }
}
