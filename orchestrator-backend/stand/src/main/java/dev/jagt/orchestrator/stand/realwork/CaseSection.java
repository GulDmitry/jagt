package dev.jagt.orchestrator.stand.realwork;

import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class CaseSection {

  private static final Set<String> KEYS =
      Set.of(
          "track",
          "host",
          "projects",
          "ticket",
          "body",
          "event",
          "must",
          "human",
          "end",
          "dry",
          "red",
          "spec",
          "gap");
  private static final String NO_PROJECT = "none";

  private final String id;
  private final String family;
  private final Map<String, List<String>> values = new HashMap<>();

  CaseSection(String id, String family) {
    this.id = id;
    this.family = family;
  }

  void put(String key, String value) {
    if (!KEYS.contains(key)) {
      throw fault("has the unknown key '" + key + "'");
    }
    if (!value.isEmpty()) {
      values.computeIfAbsent(key, _ -> new ArrayList<>()).add(value);
    }
  }

  RealWorkCase build() {
    if (family.isEmpty()) {
      throw fault("stands under no family heading");
    }
    Arrival arrives = new Arrival(all("ticket"), first("body"), first("event"));
    if (arrives.tickets().isEmpty() && arrives.event().isEmpty()) {
      throw fault("arrives as neither a ticket nor an event");
    }
    Expectation expects =
        new Expectation(
            required("must"), first("human"), required("end"), first("dry"), first("red"));
    return new RealWorkCase(id, family, track(), projects(), arrives, expects, host(), owed());
  }

  private Host host() {
    String named = first("host");
    return named.isEmpty()
        ? Host.COMMAND
        : Arrays.stream(Host.values())
            .filter(host -> host.name().toLowerCase(Locale.ROOT).equals(named))
            .findFirst()
            .orElseThrow(() -> fault("has the host '" + named + "', not command or gitlab"));
  }

  private Track track() {
    String named = required("track");
    return Arrays.stream(Track.values())
        .filter(track -> track.name().toLowerCase(Locale.ROOT).equals(named))
        .findFirst()
        .orElseThrow(() -> fault("has the track '" + named + "', not server, desktop or both"));
  }

  private List<ExampleProject> projects() {
    String named = required("projects");
    if (NO_PROJECT.equals(named)) {
      return List.of();
    }
    return Arrays.stream(named.split(","))
        .map(String::strip)
        .map(folder ->
            ExampleProject.named(folder)
                .orElseThrow(() -> fault("works '" + folder + "', which is no example project")))
        .toList();
  }

  private List<Owed> owed() {
    List<Owed> owed = new ArrayList<>();
    for (String spec : all("spec")) {
      owed.add(
          Owed.requirement(spec)
              .orElseThrow(() -> fault("names '" + spec + "' without its capability")));
    }
    all("gap").stream().map(Owed::gap).forEach(owed::add);
    if (owed.isEmpty()) {
      throw fault("names neither a spec requirement nor a gap");
    }
    return List.copyOf(owed);
  }

  private List<String> all(String key) {
    return List.copyOf(values.getOrDefault(key, List.of()));
  }

  private String first(String key) {
    return all(key).stream().findFirst().orElse("");
  }

  private String required(String key) {
    String value = first(key);
    if (value.isEmpty()) {
      throw fault("names no " + key);
    }
    return value;
  }

  private StandFailure fault(String what) {
    return new StandFailure("the real-work corpus: " + id + " " + what);
  }
}
