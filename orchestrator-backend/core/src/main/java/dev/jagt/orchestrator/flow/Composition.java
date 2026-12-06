package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.CheckerRole;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The roles a task's chart is composed of, in the order their regions are declared. */
public record Composition(List<RegionRole> roles) {

  public Composition {
    refuseSharedReadSteps(roles);
    roles =
        roles.stream().anyMatch(role -> role.kind() == RegionRole.Kind.ARBITER)
            ? List.copyOf(roles)
            : Stream.concat(roles.stream(), Stream.of(new MasterRegion())).toList();
  }

  /** The chart composed of {@code checkers}, in order, beside the core regions. */
  public static Composition of(List<CheckerRole> checkers) {
    return new Composition(checkers.stream().<RegionRole>map(CheckerRegion::new).toList());
  }

  private static void refuseSharedReadSteps(List<RegionRole> roles) {
    Map<String, String> owners = new HashMap<>();
    for (CheckerRegion region : checkerRegions(roles)) {
      for (String step : region.role().readSteps()) {
        String other = owners.putIfAbsent(step, region.id());
        if (other != null && !other.equals(region.id())) {
          throw new IllegalArgumentException(
              "read step " + step + " is named by both " + other + " and " + region.id());
        }
      }
    }
  }

  private static List<CheckerRegion> checkerRegions(List<RegionRole> roles) {
    return roles.stream()
        .filter(CheckerRegion.class::isInstance)
        .map(CheckerRegion.class::cast)
        .toList();
  }

  public static Composition builtIn() {
    return new Composition(List.of(CheckerRegion.ACCEPTANCE));
  }

  List<String> withJobs() {
    return checkerRegions(roles).stream()
        .filter(region -> region.role().jobs())
        .map(CheckerRegion::id)
        .toList();
  }

  List<String> checkers() {
    return roles.stream()
        .filter(role -> role.kind() == RegionRole.Kind.CHECKER)
        .map(RegionRole::id)
        .toList();
  }
}
