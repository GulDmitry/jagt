package dev.jagt.orchestrator.job.fault;

import java.util.ArrayList;
import java.util.List;

final class FaultTellingsModel {

  private final List<String> tellings = new ArrayList<>();

  void tell(String telling) {
    tellings.add(telling);
  }

  List<String> toldTwice() {
    return tellings.stream()
        .filter(once -> tellings.indexOf(once) != tellings.lastIndexOf(once))
        .distinct()
        .toList();
  }
}
