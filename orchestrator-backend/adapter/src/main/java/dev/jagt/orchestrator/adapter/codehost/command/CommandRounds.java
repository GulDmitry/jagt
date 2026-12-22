package dev.jagt.orchestrator.adapter.codehost.command;

import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;
import java.util.Optional;

/** A command host's round: the note ids its command prints, no head commit and no job. */
final class CommandRounds {

  private CommandRounds() {}

  static RoundIds of(OpenThreads printed) {
    return new RoundIds.Read(
        printed.newestNotes().stream()
            .map(id -> new RoundIds.OpenThread(new HostId(id), new HostId(id)))
            .toList(),
        Optional.empty(),
        List.of());
  }
}
