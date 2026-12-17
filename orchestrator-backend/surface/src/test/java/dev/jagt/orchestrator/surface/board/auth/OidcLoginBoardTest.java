package dev.jagt.orchestrator.surface.board.auth;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.session.SessionStreams;
import dev.jagt.orchestrator.surface.board.auth.attempts.LoginAudit;
import dev.jagt.orchestrator.surface.board.files.BoardFolder;
import dev.jagt.orchestrator.surface.board.files.BoardProperties;
import dev.jagt.orchestrator.surface.board.filter.Doors;
import dev.jagt.orchestrator.surface.mcp.refusal.RootToken;
import dev.jagt.orchestrator.testing.FakeHost;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

@MockitoBean(types = {UserNotifier.class, SessionStreams.class})
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
    classes = OidcLoginBoardTest.Board.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "orchestrator.auth.mode=oidc",
      "orchestrator.auth.oidc.clientId=jagt",
      "orchestrator.auth.oidc.clientSecretEnv=SSO_SECRET",
      "orchestrator.auth.oidc.allowed=owner@example.org",
      "SSO_SECRET=s3cret"
    })
@interface OidcLoginBoardTest {

  @SpringBootConfiguration
  @EnableAutoConfiguration
  @EnableConfigurationProperties({AuthProperties.class, OidcProperties.class})
  @Import({OidcLogin.class, Doors.class, LoginAudit.class})
  class Board {
    @Bean
    RouterFunction<ServerResponse> state() {
      return RouterFunctions.route().GET("/state", _ -> ServerResponse.ok().body("board")).build();
    }

    @Bean
    BoardCsp boardCsp() {
      return new BoardCsp(
          new BoardFolder(
              new BoardProperties(null),
              new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine())));
    }

    @Bean
    RootToken rootToken() {
      return _ -> false;
    }

    @Bean
    BoardUrl boardUrl() {
      return new BoardUrl("8290", "https://jagt.example.org");
    }
  }
}
