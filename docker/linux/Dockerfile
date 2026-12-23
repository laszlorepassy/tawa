# What the Linux app needs besides docker/Dockerfile: the maker of the compressed file system, and the program at the
# start of every AppImage, which opens that file system and starts what is in it. The Java runtime is from the JDK there.
FROM tawa-build
ARG RUNTIME=20251108
ARG RUNTIME_SHA256=2fca8b443c92510f1483a883f60061ad09b46b978b2631c807cd873a47ec260d
RUN apt-get update && apt-get install -y --no-install-recommends squashfs-tools && rm -rf /var/lib/apt/lists/*
RUN curl -fsSL -o /opt/appimage-runtime "https://github.com/AppImage/type2-runtime/releases/download/$RUNTIME/runtime-x86_64" \
 && echo "$RUNTIME_SHA256  /opt/appimage-runtime" | sha256sum -c -
