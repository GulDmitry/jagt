package dev.jagt.orchestrator.job.fault;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

final class FaultTellingsModel {

  private final List<String> tellings = new ArrayList<>();
  private final AtomicBoolean byHuman = new AtomicBoolean();

  void tell(String telling) {
    if (!byHuman.get()) {
      tellings.add(telling);
    }
  }

  <T> T byHuman(Supplier<T> press) {
    byHuman.set(true);
    try {
      return press.get();
    } finally {
      byHuman.set(false);
    }
  }

  List<String> toldTwice() {
    return tellings.stream()
        .filter(once -> tellings.indexOf(once) != tellings.lastIndexOf(once))
        .distinct()
        .toList();
  }
}
