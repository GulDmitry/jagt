package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.adapter.codehost.CodeHostChoice;
import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Asks the driver of the code host the project's {@code jagt.yml} chose whether it is signed in.
 */
@Component
@RequiredArgsConstructor
public class ChosenCodeHostSignIn {

  private final ConfigService configService;
  private final List<CodeHostDriver> drivers;

  public Answer<String> signedIn(String project, String hostname) {
    return CodeHostChoice.ask(
        configService,
        project,
        drivers,
        CodeHostDriver::kinds,
        (driver, host) -> driver.signedIn(host, hostname));
  }
}
