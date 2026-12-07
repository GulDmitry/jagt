package dev.jagt.orchestrator.service;

record TestTaskOpeningBuilder(StateService state, TaskBranchLookup branches) {

  TaskOpening build() {
    return new TaskOpening(state, branches);
  }
}
