package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.command.CommandReference;
import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HelpCommand implements GlobalCommand {

  /**
   * Deferred: the reference lists every command, and this is one of them — injected directly it
   * would be a cycle.
   */
  private final ObjectProvider<GlobalCommands> commands;

  @Override
  public String id() {
    return "help";
  }

  @Override
  public int rank() {
    return 160;
  }

  @Override
  public String hint() {
    return "how jagt works";
  }

  @Override
  public boolean report() {
    return true;
  }

  @Override
  public String part() {
    return "legend";
  }

  @Override
  public String run(String tail) {
    return CommandReference.text(commands.getObject().all());
  }
}
