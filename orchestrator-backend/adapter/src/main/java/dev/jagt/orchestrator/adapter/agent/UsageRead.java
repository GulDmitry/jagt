package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.SubscriptionUsage.Answer;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage.NoSubscription;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage.Unreadable;
import java.net.URI;
import java.util.Map;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;

@Slf4j
final class UsageRead {

  private UsageRead() {}

  static Answer of(
      OauthCredential credential,
      UsageEndpoint endpoint,
      URI url,
      String cli,
      Function<OauthCredential.Token, Map<String, String>> headers,
      Function<String, Answer> parse) {
    return switch (credential) {
      case null -> throw new IllegalArgumentException("credential");
      case OauthCredential.None none -> new NoSubscription();
      case OauthCredential.Failed failed -> unreadable(url, failed.cause());
      case OauthCredential.Token token ->
          switch (endpoint.get(url, headers.apply(token))) {
            case null -> throw new IllegalArgumentException("endpoint.get");
            case UsageEndpoint.Body body -> {
              Answer parsed = parse.apply(body.json());
              yield parsed instanceof Unreadable(String cause) ? unreadable(url, cause) : parsed;
            }
            case UsageEndpoint.Refused refused
                when refused.status() == 401 || refused.status() == 403 ->
                unreadable(url, refused.cause() + ", running " + cli + " refreshes the token");
            case UsageEndpoint.Refused refused -> unreadable(url, refused.cause());
            case UsageEndpoint.RateLimited limited -> {
              if (limited.first()) {
                log.atWarn()
                    .setMessage("usage read rate limited")
                    .addKeyValue("url", url)
                    .addKeyValue("cause", limited.cause())
                    .log();
              }
              yield new Unreadable(limited.cause());
            }
          };
    };
  }

  private static Answer unreadable(URI url, String cause) {
    log.atError()
        .setMessage("usage read failed")
        .addKeyValue("url", url)
        .addKeyValue("cause", cause)
        .log();
    return new Unreadable(cause);
  }
}
