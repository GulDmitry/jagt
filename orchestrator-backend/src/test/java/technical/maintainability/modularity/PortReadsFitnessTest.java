package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.host.Supervisor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import technical.maintainability.modularity.FlawedPorts.Answer;
import technical.maintainability.modularity.FlawedPorts.Guessing;
import technical.maintainability.modularity.FlawedPorts.Typed;

class PortReadsFitnessTest {

  @Test
  @Tag("scenario:principles/a-port-read-answers-untyped")
  void countsEveryPortReadAnsweringAnOptionalOrBooleanOrCollection() {
    var ports = new ClassFileImporter().importClasses(Guessing.class);

    assertThat(PortReadsFitness.failures(ports))
        .containsExactlyInAnyOrder(
            "technical.maintainability.modularity.FlawedPorts$Guessing.tail()",
            "technical.maintainability.modularity.FlawedPorts$Guessing.stamp()",
            "technical.maintainability.modularity.FlawedPorts$Guessing.open()",
            "technical.maintainability.modularity.FlawedPorts$Guessing.names()",
            "technical.maintainability.modularity.FlawedPorts$Guessing.heads()");
  }

  @Test
  void countsNoPortReadAnsweringTheReadingNorStaticParser() {
    var ports = new ClassFileImporter().importClasses(Typed.class);

    assertThat(PortReadsFitness.failures(ports)).isEmpty();
  }

  @Test
  void countsNoCapabilityPortListedAsNoOutsideRead() {
    var ports = new ClassFileImporter().importClasses(Supervisor.class);

    assertThat(PortReadsFitness.failures(ports)).isEmpty();
  }

  @Test
  void countsNoCapabilityFlagOfPortThatReadsOutside() {
    var ports = new ClassFileImporter().importClasses(AgentTranscript.class);

    assertThat(PortReadsFitness.failures(ports))
        .contains(
            "dev.jagt.orchestrator.port.agent.role.AgentTranscript"
                + ".sessionLogOf(java.nio.file.Path)")
        .doesNotContain(
            "dev.jagt.orchestrator.port.agent.role.AgentTranscript.readsWhatTheHumanTyped()");
  }

  @Test
  @Tag("scenario:principles/a-port-read-answers-untyped")
  void countsPortReadAnsweringAnswerButNoWriteOfTheSamePort() {
    var ports = new ClassFileImporter().importClasses(RequestNotes.class);

    assertThat(PortReadsFitness.failures(ports))
        .contains(
            "dev.jagt.orchestrator.port.codehost.review.RequestNotes"
                + ".notes(java.lang.String, java.lang.String)")
        .noneMatch(failure -> failure.contains(".post("));
  }

  @Test
  void countsNoModelJudgementAnsweringAnswer() {
    var ports = new ClassFileImporter().importClasses(CommandAssistant.class);

    assertThat(PortReadsFitness.failures(ports)).isEmpty();
  }

  @Test
  void skipsTheDataCarrierThatIsNoPort() {
    var ports = new ClassFileImporter().importClasses(Answer.class);

    assertThat(PortReadsFitness.failures(ports)).isEmpty();
  }
}
