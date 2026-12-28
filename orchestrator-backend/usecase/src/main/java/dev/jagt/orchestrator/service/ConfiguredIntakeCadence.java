package dev.jagt.orchestrator.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ConfiguredIntakeCadence implements IntakeCadence {

  private final ConfigService configService;

  @Override
  public int everyMinutes() {
    return configService.load().tracker().everyMinutesOrDefault();
  }
}
