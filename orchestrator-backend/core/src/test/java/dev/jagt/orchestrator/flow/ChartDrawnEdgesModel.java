package dev.jagt.orchestrator.flow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class ChartDrawnEdgesModel {

  private final TaskChart chart;

  ChartDrawnEdgesModel(TaskChart chart) {
    this.chart = chart;
  }

  Set<String> declared() {
    String render = chart.chart().render();
    Set<String> regions = regionsDrawn();
    Map<String, String> aliases = aliasesIn(render);
    Map<String, Set<String>> states = statesIn(render, regions);
    Map<String, List<String>> branches = branchesIn(render);
    return Pattern.compile("(?m)^ {8}(\\w+) --> (\\w+) : (.+)$")
        .matcher(render)
        .results()
        .filter(arrow -> !arrow.group(3).matches("\\[(?:branch|otherwise)\\]"))
        .flatMap(arrow -> expanded(arrow, regions, states, aliases, branches).stream())
        .collect(Collectors.toCollection(TreeSet::new));
  }

  private Set<String> regionsDrawn() {
    Matcher region = Pattern.compile("(?m)^    state (\\w+) \\{$").matcher(chart.chart().render());
    Set<String> names = new TreeSet<>();
    while (region.find()) {
      names.add(region.group(1));
    }
    return names;
  }

  private static Map<String, String> aliasesIn(String render) {
    return Pattern.compile("state \"(.+)\" as (\\w+_from_\\d+)")
        .matcher(render)
        .results()
        .collect(Collectors.toMap(alias -> alias.group(2), alias -> alias.group(1)));
  }

  private static Map<String, Set<String>> statesIn(String render, Set<String> regions) {
    Map<String, Set<String>> states = new HashMap<>();
    Pattern.compile("(?m)^\\s+state (?:\"(\\w+)\" as (\\w+)|(\\w+) (?:\\{|<<choice>>))")
        .matcher(render)
        .results()
        .map(node -> node.group(2) != null ? node.group(2) : node.group(3))
        .filter(id -> !id.matches(".*_from_\\d+"))
        .forEach(id ->
            regionOf(regions, id)
                .ifPresent(owner ->
                    states
                        .computeIfAbsent(owner, _ -> new TreeSet<>())
                        .add(id.substring(owner.length() + 1))));
    return states;
  }

  private static Map<String, List<String>> branchesIn(String render) {
    return Pattern.compile("(?m)^ {8}(\\w+) --> (\\w+) : \\[(?:branch|otherwise)\\]$")
        .matcher(render)
        .results()
        .collect(
            Collectors.groupingBy(
                branch -> branch.group(1),
                Collectors.mapping(branch -> branch.group(2), Collectors.toList())));
  }

  private static List<String> expanded(
      MatchResult arrow,
      Set<String> regions,
      Map<String, Set<String>> states,
      Map<String, String> aliases,
      Map<String, List<String>> branches) {
    String label = arrow.group(3).replaceAll(" \\[\\w+ history\\]$", "");
    String source = arrow.group(1);
    String region =
        aliases.containsKey(source)
            ? source.replaceAll("_from_\\d+$", "")
            : regionOf(regions, source).orElseThrow();
    boolean loops = source.equals(arrow.group(2));
    List<String> edges = new ArrayList<>();
    for (String from : sourcesOf(states, aliases, region, source)) {
      String target = loops ? from : arrow.group(2).substring(region.length() + 1);
      resolved(branches, region, target)
          .forEach(leaf -> edges.add(String.join("|", region, from, leaf, label)));
    }
    return edges;
  }

  private static Optional<String> regionOf(Set<String> regions, String id) {
    return regions.stream()
        .filter(region -> id.startsWith(region + "_"))
        .max(Comparator.comparingInt(String::length));
  }

  private static List<String> resolved(
      Map<String, List<String>> branches, String region, String target) {
    List<String> via = branches.get(region + "_" + target);
    if (via == null) {
      return List.of(target);
    }
    return via.stream()
        .flatMap(next -> resolved(branches, region, next.substring(region.length() + 1)).stream())
        .toList();
  }

  private static Set<String> sourcesOf(
      Map<String, Set<String>> statesOf, Map<String, String> aliases, String region, String id) {
    String text = aliases.get(id);
    if (text == null) {
      return Set.of(id.substring(region.length() + 1));
    }
    Set<String> all = Objects.requireNonNull(statesOf.get(region));
    if (ChartEdgeModel.ALL.equals(text)) {
      return all;
    }
    if (text.startsWith("all but ")) {
      Set<String> left = new TreeSet<>(all);
      left.removeAll(Arrays.asList(text.substring("all but ".length()).split(", ")));
      return left;
    }
    return new TreeSet<>(Arrays.asList(text.split(", ")));
  }
}
