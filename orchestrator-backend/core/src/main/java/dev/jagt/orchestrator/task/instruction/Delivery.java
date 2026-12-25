package dev.jagt.orchestrator.task.instruction;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.Set;

/** How far an instruction got to its session; each state names the states that can end it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.SIMPLE_NAME, property = "type")
public sealed interface Delivery {

  /** The states this one can pass to; empty where it is final. */
  @JsonIgnore
  Set<Class<? extends Delivery>> exits();

  /** In the ledger and rendered; ends when the session is told to read it, or it is replaced. */
  record Written(long at) implements Delivery {
    @Override
    public Set<Class<? extends Delivery>> exits() {
      return Set.of(Read.class, Superseded.class);
    }
  }

  /** The session was told to read it; ends when the session reports, or it is replaced. */
  record Read(long at) implements Delivery {
    @Override
    public Set<Class<? extends Delivery>> exits() {
      return Set.of(Taken.class, Superseded.class);
    }
  }

  /** The session reported after reading it; final. */
  record Taken(long at) implements Delivery {
    @Override
    public Set<Class<? extends Delivery>> exits() {
      return Set.of();
    }
  }

  /** A later instruction {@code by} replaced it; final. */
  record Superseded(long at, int by) implements Delivery {
    @Override
    public Set<Class<? extends Delivery>> exits() {
      return Set.of();
    }
  }
}
