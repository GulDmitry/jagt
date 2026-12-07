package dev.jagt.statechart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class ConfigurationReader<E, F> {

  private final Regions<E, F> regions;

  ConfigurationReader(Regions<E, F> regions) {
    this.regions = regions;
  }

  Configuration read(Map<String, String> plain, Map<String, String> history) {
    List<String> problems = new ArrayList<>();
    plain.keySet().stream()
        .filter(name -> regions.list().stream().noneMatch(region -> region.name().equals(name)))
        .forEach(name -> problems.add("no region " + name));
    Map<String, Enum<?>> states = new LinkedHashMap<>();
    for (Region<E, F> region : regions.list()) {
      if (!isActive(region.name(), plain)) {
        if (plain.containsKey(region.name())) {
          problems.add("region " + region.name() + " is not active");
        }
        continue;
      }
      Optional<Enum<?>> state =
          Optional.ofNullable(plain.get(region.name())).flatMap(name -> stable(region, name));
      state.ifPresentOrElse(
          s -> states.put(region.name(), s),
          () ->
              problems.add(
                  "region "
                      + region.name()
                      + " has no known state, got "
                      + plain.get(region.name())));
    }
    Map<String, Enum<?>> remembered = remembered(history, problems);
    if (!problems.isEmpty()) {
      throw new InvalidConfiguration(problems);
    }
    return new Configuration(states, remembered);
  }

  private Optional<Enum<?>> stable(Region<E, F> region, String name) {
    return region.states().stream()
        .filter(s ->
            s.name().equals(name) && !region.tree().isCompound(s) && !region.tree().isChoice(s))
        .<Enum<?>>map(s -> s)
        .findFirst();
  }

  private boolean isActive(String name, Map<String, String> plain) {
    return regions
        .enclosing(name)
        .map(o -> o.state().name().equals(plain.get(o.region())) && isActive(o.region(), plain))
        .orElse(true);
  }

  private Map<String, Enum<?>> remembered(Map<String, String> history, List<String> problems) {
    Map<String, Enum<?>> remembered = new LinkedHashMap<>();
    history.forEach((key, name) ->
        regions.list().stream()
            .map(region -> region.remembered(key, name))
            .flatMap(Optional::stream)
            .findFirst()
            .ifPresentOrElse(
                leaf -> remembered.put(key, leaf),
                () -> problems.add("history " + key + " has no known leaf, got " + name)));
    return remembered;
  }
}
