package dev.jagt.orchestrator.notify.delivery;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeReach;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

class SendProbeTest {

  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final FakeReach reach = new FakeReach();
  private final ConfigService config =
      fixedConfigService()
          .withConfig(
              ConfigFile.defaults()
                  .withNotifications(
                      NotificationsConfig.defaults()
                          .withChannels(
                              Map.of(
                                  "chat", channelDef().withKind(FakeChannelDriver.KIND).build()))))
          .build();
  private final SendProbe send =
      new SendProbe(
          new Routes(config, new DroppedChannels(new StandardEnvironment())),
          List.of(driver),
          reach);

  @Test
  @Tag("scenario:notification-routing/a-test-to-a-marked-channel")
  void endsTheMarkWhenTheTestAnswersDeliveredAndSendsOneTryOfTestPoint() {
    reach.marked(new ReachLost("notification", "chat", List.of(), "chat cannot tell deployed"));

    Delivery answer = send.send("chat");

    assertThat(answer).isEqualTo(new Delivery.Delivered());
    assertThat(reach.standing()).isEmpty();
    assertThat(driver.delivered())
        .singleElement()
        .extracting(ChannelMessage::attempt)
        .satisfies(attempt -> {
          assertThat(attempt.test()).isTrue();
          assertThat(attempt.number()).isEqualTo(1);
          assertThat(attempt.placeholders()).isEmpty();
        });
  }

  @Test
  @Tag("scenario:notification-routing/a-test-fails")
  void keepsTheMarkAndShowsTheReasonWhenTheTestAnswersFailed() {
    reach.marked(new ReachLost("notification", "chat", List.of(), "chat cannot tell deployed"));
    driver.answering(new Delivery.Failed(false, "answer invalid"));

    Delivery answer = send.send("chat");

    assertThat(answer).isEqualTo(new Delivery.Failed(false, "answer invalid"));
    assertThat(reach.standing()).hasSize(1);
  }

  @Test
  void keepsTheMarkWhenTheTestIsSkipped() {
    reach.marked(new ReachLost("notification", "chat", List.of(), "chat cannot tell deployed"));
    driver.answering(new Delivery.Skipped("already posted"));

    send.send("chat");

    assertThat(reach.standing()).hasSize(1);
  }

  @Test
  @Tag("scenario:notification-routing/a-test-send-has-its-own-key")
  void givesEachTestSendItsOwnDeliveryKey() {
    send.send("chat");
    send.send("chat");

    assertThat(driver.delivered())
        .extracting(message -> message.attempt().deliveryKey())
        .doesNotHaveDuplicates()
        .allSatisfy(key -> assertThat(key).startsWith("test:chat:"));
  }

  @Test
  void answersFailedWithoutRetryForChannelNoConfigNames() {
    assertThat(send.send("ghost")).isEqualTo(new Delivery.Failed(false, "no channel named ghost"));
  }

  @Test
  void namesTheChannelsTheConfigurationDeclares() {
    assertThat(send.channelNames()).containsExactly("chat");
  }
}
