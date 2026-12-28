package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.Set;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;

final class MineArbitraries {

  private MineArbitraries() {}

  static Arbitrary<Set<String>> mines() {
    return Arbitraries.of(MasterRight.ids()).set().ofMaxSize(MasterRight.ids().size());
  }
}
