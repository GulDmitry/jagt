package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.service.ConfigService;
import lombok.With;

@With
public record TestShipModesBuilder() {

  public static TestShipModesBuilder shipModes() {
    return new TestShipModesBuilder();
  }

  public ShipModes build(ConfigService configService) {
    return new ShipModes(configService);
  }
}
