package dev.jagt.orchestrator.surface.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.refusal.MasterToken;
import dev.jagt.orchestrator.surface.mcp.refusal.RootToken;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class McpControllerTest {

  private final JsonMapper mapper = new JsonMapper();

  @TempDir private Path root;

  private MockMvc realProtocolMvc;

  @BeforeEach
  void setUp() {
    StateService state = TestStateServiceBuilder.stateService().build(mapper, root);
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    realProtocolMvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(
                    new McpProtocolService(
                        mapper,
                        TestBuildPropertiesBuilder.buildProperties().build(),
                        state,
                        new FakeClock(),
                        List.of()),
                    state,
                    mapper,
                    new MasterToken(paths.markerPaths())))
            .build();
  }

  @Test
  void refusesCallFormCouldSendWithoutPreflight() throws Exception {
    McpProtocolService protocol = mock(McpProtocolService.class);
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(
                    protocol, mock(StateService.class), mapper, mock(MasterToken.class)))
            .build();

    MvcResult result =
        mvc.perform(
                post("/mcp")
                    .contentType(MediaType.TEXT_PLAIN)
                    .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\"}"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(415);
    verifyNoInteractions(protocol);
  }

  @Test
  void answersAnUnknownCallerUnauthorizedSoItsClientMintsItsHeaderAgain() throws Exception {
    McpProtocolService protocol = mock(McpProtocolService.class);
    when(protocol.handle(any(), any(), anyBoolean()))
        .thenReturn(
            Optional.of(
                mapper.readTree(
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-32001,\"message\":\"Unknown"
                        + " caller\"}}")));
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(
                    protocol, mock(StateService.class), mapper, mock(MasterToken.class)))
            .build();

    MvcResult result =
        mvc.perform(
                post("/mcp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(401);
  }

  @Test
  void refusesWrongMasterTokenUnauthorized() throws Exception {
    MvcResult result =
        realProtocolMvc
            .perform(
                post("/mcp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(MasterToken.HEADER, "0123abcd")
                    .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(401);
  }

  @Test
  void refusesCallPresentingNoTokenUnauthorized() throws Exception {
    MvcResult result =
        realProtocolMvc
            .perform(
                post("/mcp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(401);
  }

  @Test
  void answersNotificationWithNoContent() throws Exception {
    McpProtocolService protocol = mock(McpProtocolService.class);
    when(protocol.handle(any(), any(), anyBoolean())).thenReturn(Optional.empty());
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(
                    protocol, mock(StateService.class), mapper, mock(MasterToken.class)))
            .build();

    MvcResult result =
        mvc.perform(
                post("/mcp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(204);
  }

  @Test
  void answersMalformedJsonWithParseErrorNotServerError() throws Exception {
    MvcResult result =
        realProtocolMvc
            .perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content("{\"jsonrpc\":"))
            .andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(
            mapper
                .readTree(result.getResponse().getContentAsString())
                .path("error")
                .path("code")
                .asInt())
        .isEqualTo(-32_700);
  }

  @Test
  void servesTheStateTheBoardHolds() throws Exception {
    StateService state = mock(StateService.class);
    when(state.read()).thenReturn(new StateService.StateFile(Map.of()));
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(
                    mock(McpProtocolService.class),
                    state,
                    new JsonMapper(),
                    mock(MasterToken.class)))
            .build();

    MvcResult result = mvc.perform(get("/state")).andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentAsString()).isEqualTo("{\"tasks\":{}}");
  }

  @Test
  void passesTheMasterThatPresentsItsToken() throws Exception {
    McpProtocolService protocol = mock(McpProtocolService.class);
    when(protocol.handle(any(), any(), anyBoolean())).thenReturn(Optional.empty());
    RootToken token = header -> "s3cret".equals(header.apply(MasterToken.HEADER));
    MockMvc mvc =
        MockMvcBuilders.standaloneSetup(
                new McpController(protocol, mock(StateService.class), new JsonMapper(), token))
            .build();

    mvc.perform(
        post("/mcp")
            .contentType(MediaType.APPLICATION_JSON)
            .header(MasterToken.HEADER, "s3cret")
            .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));

    verify(protocol).handle(any(), eq(null), eq(true));
  }
}
