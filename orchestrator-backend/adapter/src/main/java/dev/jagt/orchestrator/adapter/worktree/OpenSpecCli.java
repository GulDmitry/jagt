package dev.jagt.orchestrator.adapter.worktree;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import java.io.File;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The `openspec` CLI as jagt runs it: found, at its minimum version, telemetry off. */
@Component
public class OpenSpecCli {

  static final String MINIMUM = "2.4.2";

  private static final String BINARY = "openspec";
  private static final String INSTALL = "npm i -g @fission-ai/openspec@" + MINIMUM;
  private static final Duration LIMIT = Duration.ofMinutes(2);
  private static final Pattern DOT = Pattern.compile("\\.");
  private static final Pattern VERSION = Pattern.compile("^v?(\\d{1,9}(\\.\\d{1,9})*)");

  private final Processes processes;
  private final HostMachine host;
  private final String binary;

  public OpenSpecCli(Processes processes, HostMachine host) {
    this.processes = processes;
    this.host = host;
    this.binary = host.resolve(BINARY);
  }

  /** Throws what the human is to fix: no CLI, or one older than {@link #MINIMUM}. */
  void requireSupported(Path directory) {
    Processes.Result result = run(directory, List.of("--version"));
    String reported = result.stdout().strip();
    Matcher version = VERSION.matcher(reported);
    if (!version.find()) {
      throw new PortFailure(
          "`openspec --version` said `"
              + (reported.isEmpty() ? result.stderr().strip() : reported)
              + "` and jagt needs "
              + MINIMUM
              + " or newer: "
              + askTheHuman());
    }
    if (compare(version.group(1), MINIMUM) < 0) {
      throw new PortFailure(
          "the `openspec` CLI is "
              + version.group(1)
              + " and jagt needs "
              + MINIMUM
              + " or newer: "
              + askTheHuman());
    }
  }

  Processes.Result run(Path directory, List<String> arguments) {
    if (Executables.unresolved(binary)) {
      throw new PortFailure(
          "this repository keeps openspec/ and jagt finds no `openspec` CLI: " + askTheHuman());
    }
    return processes.run(
        directory,
        LIMIT,
        environment(),
        Stream.concat(Stream.of(binary), arguments.stream()).toList());
  }

  static String raw(Processes.Result result) {
    return (result.stdout() + "\n" + result.stderr()).strip();
  }

  private static int compare(String left, String right) {
    List<Integer> first = numbers(left);
    List<Integer> second = numbers(right);
    for (int index = 0; index < Math.max(first.size(), second.size()); index++) {
      int order =
          Integer.compare(
              index < first.size() ? first.get(index) : 0,
              index < second.size() ? second.get(index) : 0);
      if (order != 0) {
        return order;
      }
    }
    return 0;
  }

  private static List<Integer> numbers(String version) {
    return DOT.splitAsStream(version).map(Integer::parseInt).toList();
  }

  private static String askTheHuman() {
    return "install or update it with `" + INSTALL + "` — ask the human, this is not yours to fix";
  }

  /**
   * The CLI is a `#!/usr/bin/env node` script, and an install puts node beside it rather than on
   * jagt's PATH.
   */
  private Map<String, String> environment() {
    String inherited = host.env("PATH").orElse(null);
    String path =
        Path.of(binary).getParent() + (inherited == null ? "" : File.pathSeparator + inherited);
    return Map.of("OPENSPEC_TELEMETRY", "0", "PATH", path);
  }

  /**
   * What `openspec archive --json` said: the diagnostics of a refusal, the warnings of a success.
   */
  record ArchiveReport(
      int exitCode, List<String> diagnostics, List<String> warnings, String output) {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    static ArchiveReport of(Processes.Result result) {
      List<String> diagnostics = new ArrayList<>();
      List<String> warnings = new ArrayList<>();
      if (result.stdout().stripLeading().startsWith("{")) {
        JsonNode report = MAPPER.readTree(result.stdout());
        for (JsonNode status : report.path("status")) {
          String fix = status.path("fix").asString();
          diagnostics.add(
              status.path("code").asString()
                  + ": "
                  + status.path("message").asString()
                  + (fix.isEmpty() ? "" : "\nfix: " + fix));
        }
        report
            .path("archive")
            .path("warnings")
            .forEach(warning -> warnings.add(warning.asString()));
      }
      return new ArchiveReport(result.exitCode(), diagnostics, warnings, OpenSpecCli.raw(result));
    }

    Optional<String> refusal() {
      if (exitCode == 0) {
        return Optional.empty();
      }
      return Optional.of(diagnostics.isEmpty() ? output : String.join("\n", diagnostics));
    }
  }
}
