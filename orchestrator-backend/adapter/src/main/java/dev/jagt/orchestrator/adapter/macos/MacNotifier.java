package dev.jagt.orchestrator.adapter.macos;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.channel.NotifierCommands;
import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.port.host.Processes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Prefers `terminal-notifier`: osascript's `display notification` is attributed to Script Editor,
 * so macOS drops it silently unless the user enabled Script Editor notifications. terminal-notifier
 * is found by name wherever installed, and one that REFUSES the banner falls back to osascript like
 * one that is absent — 3.x asks macOS for permission through its own bundle, and an ad-hoc
 * signature is not one macOS will authorise.
 */
@Component
@ConditionalOnProperty(
    prefix = "orchestrator",
    name = "platform",
    havingValue = "macos",
    matchIfMissing = true)
@ConditionalOnProperty(
    name = "orchestrator.notifier",
    havingValue = "desktop",
    matchIfMissing = true)
@Slf4j
public class MacNotifier implements UserNotifier {

  private static final Duration TIMEOUT = Duration.ofSeconds(10);

  private final OsaScript osaScript;
  private final ProcessRunner processRunner;
  private final @Nullable String terminalNotifier;

  public MacNotifier(OsaScript osaScript, ProcessRunner processRunner, NotifierCommands commands) {
    this.osaScript = osaScript;
    this.processRunner = processRunner;
    String resolved =
        Executables.resolve(
            Objects.requireNonNullElse(commands.terminalNotifierCommand(), "terminal-notifier"));
    terminalNotifier = Executables.unresolved(resolved) ? null : resolved;
  }

  @Override
  public void notify(@Nullable String title, @Nullable String message, @Nullable String link) {
    String notifier = terminalNotifier;
    if (notifier != null && bannerShown(notifier, title, message, link)) {
      return;
    }
    displayNotification(title, message);
  }

  private boolean bannerShown(
      String notifier, @Nullable String title, @Nullable String message, @Nullable String link) {
    try {
      processRunner
          .run(null, TIMEOUT, command(notifier, title, message, link))
          .expectSuccess("terminal-notifier");
      return true;
    } catch (Processes.CommandFailed e) {
      log.atWarn()
          .setMessage("terminal-notifier failed")
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "falling back to osascript")
          .log();
      return false;
    }
  }

  private void displayNotification(@Nullable String title, @Nullable String message) {
    try {
      osaScript.run(
          "display notification "
              + OsaScript.string(message == null ? "" : message)
              + " with title "
              + OsaScript.string(title == null ? "jagt" : title));
    } catch (Processes.CommandFailed e) {
      // A broken notification must never fail the flow that raised it.
      log.atWarn().setMessage("notification failed").addKeyValue("cause", e.toString()).log();
    }
  }

  /** {@code -open} is what makes the banner clickable; osascript has no equivalent. */
  static List<String> command(
      String terminalNotifier,
      @Nullable String title,
      @Nullable String message,
      @Nullable String link) {
    List<String> command =
        new ArrayList<>(
            List.of(
                terminalNotifier,
                "-title",
                title == null ? "jagt" : title,
                "-message",
                message == null ? "" : message,
                "-sound",
                "default"));
    if (link != null) {
      command.addAll(List.of("-open", link));
    }
    return List.copyOf(command);
  }
}
