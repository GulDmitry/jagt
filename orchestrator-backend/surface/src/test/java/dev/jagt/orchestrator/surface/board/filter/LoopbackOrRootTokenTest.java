package dev.jagt.orchestrator.surface.board.filter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.surface.mcp.refusal.MasterToken;
import dev.jagt.orchestrator.testing.FakeHost;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

class LoopbackOrRootTokenTest {

  static Stream<String> loopbackPeers() throws UnknownHostException {
    byte[] ipv6Loopback = new byte[16];
    ipv6Loopback[15] = 1;
    String ipv4Loopback = InetAddress.getLoopbackAddress().getHostAddress();
    return Stream.of(
        ipv4Loopback,
        InetAddress.getByAddress(ipv6Loopback).getHostAddress(),
        "::ffff:" + ipv4Loopback);
  }

  @ParameterizedTest
  @CsvSource({
    "192.168.1.20, X-Working-Directory, /work/task-1",
    "127.0.0.1, X-Forwarded-For, 127.0.0.1",
    "127.0.0.1, Forwarded, for=127.0.0.1",
    "peer.invalid, X-Working-Directory, /work/task-1"
  })
  void refusesPeerOffLoopbackOrForwardedOrUnparsableThatNamesNoToken(
      String peer, String header, String value, @TempDir Path root) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
    request.setRemoteAddr(peer);
    request.addHeader(header, value);
    LoopbackOrRootToken door =
        new LoopbackOrRootToken(
            new MasterToken(
                new OrchestratorPaths(
                        OrchestratorProperties.defaults()
                            .withRoot(root.toString())
                            .withData(root.toString()),
                        FakeHost.machine())
                    .markerPaths()));

    assertThat(door.authorize(() -> null, new RequestAuthorizationContext(request)).isGranted())
        .isFalse();
  }

  @Test
  void admitsPeerOffLoopbackPresentingTheMasterToken(@TempDir Path root) throws Exception {
    MasterToken token =
        new MasterToken(
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString()),
                    FakeHost.machine())
                .markerPaths());
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
    request.setRemoteAddr(
        InetAddress.getByAddress(new byte[] {(byte) 192, (byte) 168, 1, 20}).getHostAddress());
    request.addHeader(MasterToken.HEADER, Files.readString(root.resolve("jagt/master-token")));

    assertThat(
            new LoopbackOrRootToken(token)
                .authorize(() -> null, new RequestAuthorizationContext(request))
                .isGranted())
        .isTrue();
  }

  @ParameterizedTest
  @MethodSource("loopbackPeers")
  void admitsSessionOnTheSameMachineByItsWorktreeHeader(String peer, @TempDir Path root) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/mcp");
    request.setRemoteAddr(peer);
    request.addHeader("X-Working-Directory", "/work/task-1");
    LoopbackOrRootToken door =
        new LoopbackOrRootToken(
            new MasterToken(
                new OrchestratorPaths(
                        OrchestratorProperties.defaults()
                            .withRoot(root.toString())
                            .withData(root.toString()),
                        FakeHost.machine())
                    .markerPaths()));

    assertThat(door.authorize(() -> null, new RequestAuthorizationContext(request)).isGranted())
        .isTrue();
  }
}
