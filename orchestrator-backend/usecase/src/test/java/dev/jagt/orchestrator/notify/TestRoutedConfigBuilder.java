package dev.jagt.orchestrator.notify;

import static dev.jagt.orchestrator.notify.TestChannelDefBuilder.channelDef;
import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestRoutedConfigBuilder(List<String> points, List<RouteDef> routes, String kind) {

  public static TestRoutedConfigBuilder routedConfig() {
    return routedConfig(null);
  }

  public static TestRoutedConfigBuilder routedConfig(@Nullable String expires) {
    return new TestRoutedConfigBuilder(
        List.of("deployed"),
        List.of(new RouteDef("chat", "t", "x", null, expires)),
        FakeChannelDriver.KIND);
  }

  public ConfigService build() {
    return fixedConfigService()
        .withConfig(
            ConfigFile.defaults()
                .withNotifications(
                    NotificationsConfig.defaults()
                        .withChannels(
                            routes.stream()
                                .map(RouteDef::channel)
                                .distinct()
                                .collect(
                                    Collectors.toMap(
                                        Function.identity(),
                                        _ -> channelDef().withKind(kind).build())))
                        .withPoints(
                            points.stream()
                                .collect(Collectors.toMap(Function.identity(), _ -> routes)))))
        .build();
  }
}
