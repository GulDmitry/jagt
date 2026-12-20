package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The one way a headless CLI process runs: refused while the breaker is open, and its outcome fed
 * back to it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class AssistantProcess {

  private final Processes runner;
  private final AssistantBreaker breaker;
  private final HostMachine host;
  private final HeadlessReplies replies;

  Path scratchDir() {
    return host.temp();
  }

  Processes.Result run(Path cwd, Duration timeout, List<String> command) {
    breaker.admit();
    Processes.Result result;
    boolean finished = false;
    try {
      result = runner.run(cwd, timeout, command);
      finished = true;
    } finally {
      if (!finished) {
        breaker.inconclusive();
      }
    }
    ProviderFault.Reading reading = ProviderFault.of(result);
    switch (reading.verdict()) {
      case REACHED -> breaker.succeeded();
      case FAILED -> breaker.failed(reading.cause());
      default -> breaker.inconclusive();
    }
    return result;
  }

  HeadlessReply booked(
      Path cwd,
      Duration timeout,
      List<String> cmd,
      AssistantCallKind kind,
      String label,
      int promptChars) {
    Processes.Result result;
    try {
      result = run(cwd, timeout, cmd);
    } catch (Processes.CommandFailed e) {
      // A timeout kills the CLI: no envelope, so the tokens already burned are unknowable, not
      // zero.
      log.atWarn()
          .setMessage("assistant call did not return")
          .addKeyValue("ref", label)
          .addKeyValue("cause", e.toString())
          .addKeyValue("limit", timeout)
          .addKeyValue("effect", "token cost unmeasured")
          .log();
      return HeadlessReply.failed(TokenUsage.NONE, "did not return: " + e.getMessage());
    }
    return replies.judged(result, kind, label, promptChars);
  }
}
