# The whole Android toolchain, so the host needs nothing but Docker.
# Temurin 17 is what Android Gradle Plugin 8 is tested against; the host JDK is never read.
# Pinned by digest, so every build starts from the same bytes: the 17-jdk image index of 2026-12-03
# (Temurin 17.0.21.1+2 on Ubuntu 26.04). To move it, `docker pull eclipse-temurin:17-jdk` prints the new digest.
FROM eclipse-temurin:17-jdk@sha256:0a05b81b23c4695bbf6bfcd057feb642db27709891e77b97eedfd564800b4ffe

ARG CMDLINE_TOOLS_VERSION=11076708
# The SHA-256 Google published for that zip on developer.android.com/studio. A new version needs its own.
ARG CMDLINE_TOOLS_SHA256=2d2d50857e4eb553af5a6dc3ad507a17adf43d115264b1afc116f95c92e5e258
ARG COMPILE_SDK=34
ARG BUILD_TOOLS=34.0.0

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    GRADLE_USER_HOME=/gradle \
    DEBIAN_FRONTEND=noninteractive

RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip curl make git \
    && rm -rf /var/lib/apt/lists/*

# sdkmanager insists on living at cmdline-tools/latest, and the zip unpacks to
# cmdline-tools/, so the move is not cosmetic.
RUN mkdir -p "$ANDROID_HOME/cmdline-tools" \
    && curl -fsSL -o /tmp/cmdline-tools.zip \
    "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip" \
    && echo "${CMDLINE_TOOLS_SHA256}  /tmp/cmdline-tools.zip" | sha256sum -c - \
    && unzip -q /tmp/cmdline-tools.zip -d "$ANDROID_HOME/cmdline-tools" \
    && mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest" \
    && rm /tmp/cmdline-tools.zip

ENV PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

# Licences are accepted here so no build ever stops on a prompt.
RUN yes | sdkmanager --licenses > /dev/null \
    && sdkmanager --install \
    "platform-tools" \
    "platforms;android-${COMPILE_SDK}" \
    "build-tools;${BUILD_TOOLS}" \
    && sdkmanager --list_installed

# The Gradle home is a named volume at run time. Making it world-writable here
# lets the container run as the caller's uid without root-owned files landing
# in the mounted source tree.
RUN mkdir -p /gradle && chmod 777 /gradle
# find(1), not chmod -R: in a build, root's `chmod -R` can stop with "Permission denied" on a
# file an earlier layer wrote, without reading it - seen on QNAP Container Station
# (docker 27.1.2-qnap8, overlay2), where the chmod could not even reach the SDK's
# .knownPackages while the same chmod through find went through. The permissions land the
# same as chmod a+rX: a+rx on every directory, a+r on every file, and a+x on any file that already had an execute bit.
RUN find "$ANDROID_HOME" -type d -exec chmod a+rx {} + \
    && find "$ANDROID_HOME" -type f -exec chmod a+r {} + \
    && find "$ANDROID_HOME" -type f -perm /111 -exec chmod a+x {} +

# Running as the caller's uid means there is no passwd entry and HOME falls back
# to "/", which is root-owned: the Android Gradle Plugin then dies trying to
# create /.android. Point both at the writable Gradle volume instead.
ENV HOME=/gradle \
    ANDROID_USER_HOME=/gradle/.android

WORKDIR /workspace
