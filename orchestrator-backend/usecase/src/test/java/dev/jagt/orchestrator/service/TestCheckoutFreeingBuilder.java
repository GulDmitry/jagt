package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.git.CheckoutFreeing;
import dev.jagt.orchestrator.testing.FakeGitProcesses;

record TestCheckoutFreeingBuilder(FakeGitProcesses git) {

  CheckoutFreeing build() {
    return new CheckoutFreeing(git.commands(), new TestBranchQueriesBuilder(git).build());
  }
}
