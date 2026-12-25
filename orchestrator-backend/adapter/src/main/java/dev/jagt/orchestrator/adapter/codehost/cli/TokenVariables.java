package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * The environment variables a CLI reads its token from, and which of them jagt's own environment
 * sets.
 */
public record TokenVariables(Function<String, Optional<String>> env, List<String> names) {

  /** Names read from the host's environment. */
  public static TokenVariables ofHost(HostMachine host, String... names) {
    return new TokenVariables(host::env, List.of(names));
  }

  /** The first variable set to a value, empty where the CLI reads its own stored login. */
  public String set() {
    return names.stream()
        .filter(name -> env.apply(name).filter(value -> !value.isBlank()).isPresent())
        .findFirst()
        .orElse("");
  }
}
