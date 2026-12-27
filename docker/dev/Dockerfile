# What the scripts of the project run in, so that the PC needs nothing but Docker. dev.sh builds and starts it.
FROM debian:trixie-slim
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates docker-cli gh git \
 && rm -rf /var/lib/apt/lists/*
