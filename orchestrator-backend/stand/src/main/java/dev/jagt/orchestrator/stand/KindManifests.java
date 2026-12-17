package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class KindManifests {

  private final Path manifest;

  KindManifests(Path manifest) {
    this.manifest = manifest;
  }

  void write(Path root) throws IOException {
    Files.writeString(root.resolve("kubernetes.yml"), applied(Files.readString(manifest)));
    Files.writeString(root.resolve("seed.yml"), seedPod());
  }

  private String applied(String dist) {
    String text = swap(dist, "registry.example.com/my-jagt:latest", KindCluster.RUN);
    text = swap(text, "  replicas: 1", "  replicas: 0");
    return swap(
        text,
        "  JAGT_PASSWORD_HASH: \"\"",
        """
          JAGT_PASSWORD_HASH: ""
          ORCHESTRATOR_CONFIG_FILE: %s
          GIT_CONFIG_COUNT: "1"
          GIT_CONFIG_KEY_0: safe.directory
          GIT_CONFIG_VALUE_0: "*"
          GIT_AUTHOR_NAME: stand
          GIT_AUTHOR_EMAIL: stand@example.com
          GIT_COMMITTER_NAME: stand
          GIT_COMMITTER_EMAIL: stand@example.com\
        """
            .formatted(SeedPod.FIXTURES.resolve("jagt.yml")));
  }

  private String swap(String text, String from, String to) {
    if (!text.contains(from)) {
      throw new StandFailure(manifest + " no longer holds " + from);
    }
    return text.replace(from, to);
  }

  private static String seedPod() {
    return """
    apiVersion: v1
    kind: Pod
    metadata:
      name: seed
    spec:
      restartPolicy: Never
      terminationGracePeriodSeconds: 0
      securityContext:
        runAsNonRoot: true
        seccompProfile:
          type: RuntimeDefault
      containers:
        - name: seed
          image: %s
          command: [sleep, "600"]
          securityContext:
            allowPrivilegeEscalation: false
            capabilities:
              drop: [ALL]
          volumeMounts:
            - name: data
              mountPath: /data
      volumes:
        - name: data
          persistentVolumeClaim:
            claimName: jagt-data
    """
        .formatted(KindCluster.RUN);
  }
}
