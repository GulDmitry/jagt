package dev.jagt.orchestrator.surface.board;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.flow.view.TaskView;

final class FakeRepliesCommand implements GlobalCommand {

  @Override
  public String id() {
    return "replies";
  }

  @Override
  public String hint() {
    return "the drafted answers";
  }

  @Override
  public int rank() {
    return 20;
  }

  @Override
  public boolean report() {
    return true;
  }

  @Override
  public boolean offeredOn(TaskView task) {
    return task.draftedReplies();
  }

  @Override
  public String run(String tail) {
    return "";
  }
}
