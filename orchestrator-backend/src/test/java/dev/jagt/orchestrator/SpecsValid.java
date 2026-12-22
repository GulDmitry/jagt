package dev.jagt.orchestrator;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class SpecsValid {

  private static final Path SOURCES = Path.of("../docs/technology-sources.md");
  private static final Pattern MINIMUM =
      Pattern.compile("(?m)^\\| OpenSpec \\|[^|]*\\| (\\d+(?:\\.\\d+)*)");
  private static final Pattern VERSION = Pattern.compile("^v?(\\d+(?:\\.\\d+)*)");
  private static final Pattern DOT = Pattern.compile("\\.");
  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private SpecsValid() {}

  static List<String> problems() {
    String minimum = minimum(SourceRoots.read(SOURCES));
    Optional<String> reported = run("--version");
    if (reported.isEmpty() || olderThan(reported.get(), minimum)) {
      return List.of(installRefusal(reported, minimum));
    }
    return invalidItems(
        run("validate", "--all", "--strict", "--no-interactive", "--json").orElse(""));
  }

  static String minimum(String technologySources) {
    Matcher row = MINIMUM.matcher(technologySources);
    if (!row.find()) {
      throw new IllegalStateException("docs/technology-sources.md holds no OpenSpec row");
    }
    return row.group(1);
  }

  static boolean olderThan(String reported, String minimum) {
    Matcher version = VERSION.matcher(reported.strip());
    if (!version.find()) {
      return true;
    }
    List<Integer> have = numbers(version.group(1));
    List<Integer> need = numbers(minimum);
    for (int index = 0; index < Math.max(have.size(), need.size()); index++) {
      int order =
          Integer.compare(
              index < have.size() ? have.get(index) : 0, index < need.size() ? need.get(index) : 0);
      if (order != 0) {
        return order < 0;
      }
    }
    return false;
  }

  private static List<Integer> numbers(String version) {
    return DOT.splitAsStream(version).map(Integer::parseInt).toList();
  }

  static String installRefusal(Optional<String> reported, String minimum) {
    return "the `openspec` CLI "
        + reported.map(said -> "reports `" + said.strip() + "`").orElse("is not installed")
        + " and jagt needs "
        + minimum
        + " or newer: install it with `npm i -g @fission-ai/openspec@"
        + minimum
        + "`";
  }

  static List<String> invalidItems(String validateJson) {
    List<String> problems = new ArrayList<>();
    if (!validateJson.stripLeading().startsWith("{")) {
      problems.add("openspec validate answered no JSON: " + validateJson.strip());
      return problems;
    }
    for (JsonNode item : MAPPER.readTree(validateJson).path("items")) {
      if (!item.path("valid").asBoolean()) {
        for (JsonNode issue : item.path("issues")) {
          problems.add(
              item.path("type").asString()
                  + " "
                  + item.path("id").asString()
                  + ": "
                  + issue.path("level").asString()
                  + " "
                  + issue.path("path").asString()
                  + ": "
                  + issue.path("message").asString());
        }
      }
    }
    return problems;
  }

  private static Optional<String> run(String... arguments) {
    List<String> command = new ArrayList<>(List.of("openspec"));
    command.addAll(List.of(arguments));
    ProcessBuilder process =
        new ProcessBuilder(command)
            .directory(Path.of("..").toFile())
            .redirectError(Redirect.DISCARD);
    process.environment().put("OPENSPEC_TELEMETRY", "0");
    try {
      Process started = process.start();
      String output = new String(started.getInputStream().readAllBytes(), UTF_8);
      started.waitFor();
      return Optional.of(output);
    } catch (IOException _) {
      return Optional.empty();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted while running " + command, e);
    }
  }
}
