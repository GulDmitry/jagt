package dev.jagt.orchestrator.service.relay;

import static dev.jagt.orchestrator.service.relay.TestContextMigrationBuilder.contextMigration;

import dev.jagt.orchestrator.service.StateService;
import java.time.Clock;
import lombok.With;

@With
public record TestInstructionWriterBuilder() {

  public static TestInstructionWriterBuilder instructionWriter() {
    return new TestInstructionWriterBuilder();
  }

  public InstructionWriter build(StateService state, CarriedBlock carried, Clock clock) {
    return new InstructionWriter(state, carried, contextMigration().build(), clock);
  }
}
