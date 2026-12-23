# What the Windows app needs besides docker/Dockerfile: the installer maker, and a Windows JDK to take the Java runtime
# and the exe from. Nothing of it runs here. Its version should be that of the JDK of the image below.
FROM tawa-build
ARG JDK=21.0.13.1_2
ARG JDK_SHA256=bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2
RUN apt-get update && apt-get install -y --no-install-recommends nsis && rm -rf /var/lib/apt/lists/*
RUN curl -fsSL -o /tmp/jdk.zip "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-$(echo $JDK | sed 's/_/%2B/')/OpenJDK21U-jdk_x64_windows_hotspot_$JDK.zip" \
 && echo "$JDK_SHA256  /tmp/jdk.zip" | sha256sum -c - \
 && mkdir /opt/windows-jdk && unzip -q /tmp/jdk.zip '*/jmods/*' -d /tmp/jdk && mv /tmp/jdk/*/jmods /opt/windows-jdk/ \
 && rm -r /tmp/jdk.zip /tmp/jdk
