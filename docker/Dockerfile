FROM ubuntu:22.04

LABEL description="Android APK build environment for Hermes Voice APK"
LABEL project="C25-Ok-Hermes-APK"

ENV DEBIAN_FRONTEND=noninteractive

# System deps
RUN apt-get update && apt-get install -y --no-install-recommends \
    openjdk-17-jdk-headless \
    wget \
    unzip \
    git \
    curl \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Android SDK
ENV ANDROID_HOME=/opt/android-sdk
ENV SDK_MANAGER=$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager

RUN mkdir -p $ANDROID_HOME/cmdline-tools && \
    cd /tmp && \
    wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O cmdline-tools.zip && \
    unzip -q cmdline-tools.zip -d $ANDROID_HOME/cmdline-tools/ && \
    mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest && \
    rm -f /tmp/cmdline-tools.zip

# Accept licenses & install SDK
RUN yes | $SDK_MANAGER --sdk_root=$ANDROID_HOME "platforms;android-34" "build-tools;34.0.0" "platform-tools" > /dev/null 2>&1

# PATH
ENV PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools

# Gradle
ARG GRADLE_VERSION=8.10
RUN cd /tmp && \
    wget -q https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip -O gradle.zip && \
    unzip -q gradle.zip -d /opt/ && \
    rm -f gradle.zip && \
    ln -sf /opt/gradle-${GRADLE_VERSION}/bin/gradle /usr/local/bin/gradle

# Verify
RUN java -version && gradle --version 2>&1 | head -3 && $SDK_MANAGER --list 2>&1 | head -5

WORKDIR /workspace
CMD ["bash"]