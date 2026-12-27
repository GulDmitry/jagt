package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class CommandChannelTest {

  private static final ChannelMessage DEPLOYED =
      new ChannelMessage("deployed", "ABC-42", null, "deployed", "landed", Attempt.untracked());

  @Test
  void isTheDriverOfKindCommand() {
    assertThat(new CommandChannel(new ProcessRunner(new ChildProcesses())).kind())
        .isEqualTo("command");
  }

  @Test
  void givesTheMessageAsOneJsonObjectOnTheCommandsInput(@TempDir Path dir) throws Exception {
    Path out = dir.resolve("out.json");
    ChannelAddress address =
        new ChannelAddress("ops", "command", "", List.of("sh", "-c", "cat > " + out));

    new CommandChannel(new ProcessRunner(new ChildProcesses())).deliver(address, DEPLOYED);

    assertThat(Files.readString(out))
        .isEqualTo(
            "{\"event\":\"deployed\",\"task\":\"ABC-42\",\"title\":\"deployed\",\"body\":\"land"
                + "ed\"}");
  }

  @Test
  void answersDeliveredWhenTheCommandExitsZero() {
    ChannelAddress address =
        new ChannelAddress("ops", "command", "", List.of("sh", "-c", "exit 0"));

    assertThat(
            new CommandChannel(new ProcessRunner(new ChildProcesses())).deliver(address, DEPLOYED))
        .isEqualTo(new Delivery.Delivered());
  }

  @Test
  void answersFailedWithoutRetryWhenTheCommandExitsWithAnyOtherCode() {
    ChannelAddress address =
        new ChannelAddress("ops", "command", "", List.of("sh", "-c", "echo bad words >&2; exit 3"));

    assertThat(
            new CommandChannel(new ProcessRunner(new ChildProcesses())).deliver(address, DEPLOYED))
        .isEqualTo(new Delivery.Failed(false, "channel command exit 3: bad words"));
  }

  @Test
  void answersFailedWithRetryWhenTheCommandExitsSeventyFive() {
    ChannelAddress address =
        new ChannelAddress("ops", "command", "", List.of("sh", "-c", "echo later; exit 75"));

    assertThat(
            new CommandChannel(new ProcessRunner(new ChildProcesses())).deliver(address, DEPLOYED))
        .isEqualTo(new Delivery.Failed(true, "channel command exit 75: later"));
  }

  @Test
  void throwsWhenTheCommandCannotStart() {
    ChannelAddress address =
        new ChannelAddress("ops", "command", "", List.of("no-such-binary-abc"));

    assertThatThrownBy(() ->
            new CommandChannel(new ProcessRunner(new ChildProcesses())).deliver(address, DEPLOYED))
        .isInstanceOf(RuntimeException.class);
  }

  @ParameterizedTest
  @MethodSource("emptyCommands")
  void faultsChannelWhoseCommandRunsNothing(List<String> command) {
    ChannelAddress address = new ChannelAddress("ops", "command", "", command);

    assertThat(new CommandChannel(new ProcessRunner(new ChildProcesses())).faults(address))
        .containsExactly(new ChannelDriver.Fault("command", "is empty, so nothing is run"));
  }

  static Stream<List<String>> emptyCommands() {
    return Stream.of(List.of(), List.of(" "));
  }

  @Test
  void findsNothingWrongWithChannelWhoseCommandNamesProgram() {
    ChannelAddress address = new ChannelAddress("ops", "command", "", List.of("cat"));

    assertThat(new CommandChannel(new ProcessRunner(new ChildProcesses())).faults(address))
        .isEmpty();
  }
}
