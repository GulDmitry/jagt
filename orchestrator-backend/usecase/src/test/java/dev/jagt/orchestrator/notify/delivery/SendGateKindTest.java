package dev.jagt.orchestrator.notify.delivery;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.point.PointStands;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.port.TaskStore;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class SendGateKindTest {

  private final Routes routes =
      new Routes(
          fixedConfigService()
              .withConfig(
                  ConfigFile.defaults()
                      .withNotifications(
                          NotificationsConfig.defaults()
                              .withChannels(
                                  Map.of("chat", channelDef().withKind("model").build()))))
              .build(),
          new DroppedChannels(new StandardEnvironment()));
  private final SendGate gate =
      new SendGate(
          mock(TaskStore.class), mock(PointStands.class), routes, mock(Messages.class), List.of());

  @Test
  void namesTheKindOfTheChannelItIsToldTo() {
    assertThat(gate.kindOf("chat")).isEqualTo("model");
  }
}
