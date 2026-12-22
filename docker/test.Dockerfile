# The build image plus the shared libraries the Android emulator needs.
FROM tawa-build
RUN apt-get update && apt-get install -y --no-install-recommends \
    libasound2t64 libdbus-1-3 libdrm2 libegl1 libfontconfig1 libgbm1 libgl1 libnss3 libpulse0 \
    libx11-6 libx11-xcb1 libxcb-cursor0 libxcomposite1 libxcursor1 libxdamage1 libxext6 libxfixes3 \
    libxi6 libxkbcommon0 libxkbfile1 libxrender1 libxtst6 \
 && rm -rf /var/lib/apt/lists/*
