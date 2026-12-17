package dev.jagt.statechart;

import java.util.HashMap;
import java.util.Map;

final class DeclRegistry<E, F> {

  private final Map<String, RegionDecls<E, F>> decls = new HashMap<>();

  RegionDecls<E, F> of(String region) {
    return decls.computeIfAbsent(region, _ -> new RegionDecls<>());
  }
}
