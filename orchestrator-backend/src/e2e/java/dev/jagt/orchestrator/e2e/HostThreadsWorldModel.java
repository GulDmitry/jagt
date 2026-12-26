package dev.jagt.orchestrator.e2e;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;
import java.util.Optional;

final class HostThreadsWorldModel {

  private HostThreadsWorldModel() {}

  static void theHostReads(
      CodeHost codeHost, String request, List<String> threads, List<String> failingJobs) {
    doReturn(new Reading.Read<>(OpenThreads.of(List.of(), threads, "")))
        .when(codeHost)
        .openThreads(any(), eq(request));
    doReturn(
            new RoundIds.Read(
                threads.stream()
                    .map(thread -> new RoundIds.OpenThread(new HostId(thread), new HostId(thread)))
                    .toList(),
                Optional.of(new HostId("c0ffee")),
                failingJobs.stream().map(HostId::new).toList()))
        .when(codeHost)
        .roundIds(any(), eq(request), any());
  }
}
