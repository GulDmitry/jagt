package dev.jagt.orchestrator.adapter.codehost.command;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/** Closes and reads a request through the project's own commands. */
@RequiredArgsConstructor
final class CommandRequests implements RequestDriver {

  private final CommandRun run;

  @Override
  public Answer<String> closeRequest(HostSettings host, String requestUrl) {
    List<String> command = host.host().writes().closeCommand();
    if (command.isEmpty()) {
      return Answer.failed(TokenUsage.NONE, host.key("closeCommand") + " is not set");
    }
    return run.run(host, "closeCommand", command, Map.of("{request}", requestUrl));
  }

  @Override
  public Answer<String> openRequest(HostSettings host, String remoteUrl, RequestDraft draft) {
    return Answer.unavailable();
  }

  @Override
  public Answer<String> openRequestOf(HostSettings host, String remoteUrl, String branch) {
    return Answer.unavailable();
  }

  @Override
  public Answer<OpenThreads> openThreads(HostSettings host, String requestUrl) {
    if (host.host().notesCommand().isEmpty()) {
      return new Answer<>(Optional.of(OpenThreads.NONE), TokenUsage.NONE);
    }
    Answer<String> printed =
        run.run(host, "notesCommand", host.host().notesCommand(), Map.of("{request}", requestUrl));
    if (printed.facts().isEmpty()) {
      return HostAnswers.failureOf(printed);
    }
    List<String> ids =
        printed.facts().get().lines().map(String::strip).filter(id -> !id.isEmpty()).toList();
    return new Answer<>(Optional.of(OpenThreads.of(ids, ids, "")), TokenUsage.NONE);
  }

  @Override
  public RoundIds roundIds(HostSettings host, String requestUrl) {
    if (host.host().notesCommand().isEmpty()) {
      return RoundIds.unread(Observation.Cause.UNPARSED);
    }
    return openThreads(host, requestUrl)
        .facts()
        .map(CommandRounds::of)
        .orElseGet(() -> RoundIds.unread(Observation.Cause.FAILED));
  }

  @Override
  public Answer<List<String>> resolvedNotes(HostSettings host, String requestUrl) {
    return new Answer<>(Optional.of(List.of()), TokenUsage.NONE);
  }

  @Override
  public Answer<String> requestFingerprint(HostSettings host, String requestUrl) {
    return Answer.unavailable();
  }
}
