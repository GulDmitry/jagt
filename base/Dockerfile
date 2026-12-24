FROM eclipse-temurin:25-jre-noble@sha256:e3b6f7887a50f20d8f07abf279d8a81a5953fb398a9555bd9edd56b9bd15968c
ARG HERDR_VERSION=v0.9.5
ARG HERDR_SHA256_X86_64=14d9e8bc8b4a9e0118d77c32266f76d461f09b40342eb23752960bd89f59929d
ARG HERDR_SHA256_AARCH64=17d7536f2da50859523680ef279dffcac8e4a235f4e46fe8da6c2ec44141897c
RUN apt-get update \
 && apt-get upgrade -y --no-install-recommends \
 && apt-get install -y --no-install-recommends git curl tmux tini procps lsof openssh-client \
 && rm -rf /var/lib/apt/lists/* \
 && case "$(uname -m)" in \
      x86_64) herdr_asset=herdr-linux-x86_64; herdr_sha=$HERDR_SHA256_X86_64 ;; \
      aarch64) herdr_asset=herdr-linux-aarch64; herdr_sha=$HERDR_SHA256_AARCH64 ;; \
      *) echo "no herdr asset for $(uname -m)" >&2; exit 1 ;; \
    esac \
 && curl -fsSL -o /usr/local/bin/herdr "https://github.com/herdrdev/herdr/releases/download/${HERDR_VERSION}/${herdr_asset}" \
 && echo "${herdr_sha}  /usr/local/bin/herdr" | sha256sum -c - \
 && chmod 0755 /usr/local/bin/herdr \
 && useradd --no-create-home --home-dir /data/home --uid 10001 --gid 0 jagt \
 && mkdir -p /app /data/home \
 && chgrp -R 0 /app /data \
 && chmod -R g=u /app /data
