package dev.jagt.orchestrator.stand;

import java.util.List;

final class GhRefusal {

  private final StandStore store;

  GhRefusal(StandStore store) {
    this.store = store;
  }

  StandFailure approval(List<String> args) {
    store.recordApproval(String.join(" ", args));
    return new StandFailure("a stand host approves, merges and closes nothing: " + args);
  }

  StandFailure refuse(List<String> args) {
    return new StandFailure("the stand's gh does not answer " + String.join(" ", args));
  }
}
