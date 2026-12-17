package dev.jagt.orchestrator.surface.board;

import dev.jagt.orchestrator.command.GlobalCommand;

record FakeDeclaredCommand(String id, String hint, boolean report, int rank)
    implements GlobalCommand {
  @Override
  public String run(String tail) {
    return tail.isBlank() ? id + " report" : id + " report about " + tail;
  }
}
