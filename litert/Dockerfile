# Builds the native library that runs the letter model: the LiteRT interpreter with nothing but the
# ops that the model uses. Run it again when the model, this directory or LiteRT changes, from the
# root of the project:
#
#   docker build -f litert/Dockerfile --output app/src/main/jniLibs .
#
# Based on docker_build/hermetic_build.Dockerfile of LiteRT, and the guide to reduce its size:
# https://developers.google.com/edge/litert/build/reduce_binary_size
FROM ubuntu:24.04 AS build

# v2.5.0
ARG LITERT_COMMIT=e12b78b3e474e4e6f35cb9d15258d3f4b6d9c765
# The same as minSdk.
ARG MIN_SDK=24
# Every job may take more than 1 GB of memory.
ARG JOBS=8

RUN apt-get update && \
    apt-get install -y --no-install-recommends \
        ca-certificates clang-18 curl git libc++-dev libstdc++-14-dev patch python3 unzip && \
    rm -rf /var/lib/apt/lists/*

RUN curl -fsSL -o /usr/local/bin/bazel \
        https://github.com/bazelbuild/bazelisk/releases/download/v1.27.0/bazelisk-linux-amd64 && \
    echo "e1508323f347ad1465a887bc5d2bfb91cffc232d11e8e997b623227c6b32fb76  /usr/local/bin/bazel" \
        | sha256sum -c && \
    chmod +x /usr/local/bin/bazel

RUN curl -fsSL -o /tmp/ndk.zip \
        https://dl.google.com/android/repository/android-ndk-r28c-linux.zip && \
    echo "dfb20d396df28ca02a8c708314b814a4d961dc9074f9a161932746f815aa552f  /tmp/ndk.zip" \
        | sha256sum -c && \
    unzip -q /tmp/ndk.zip -d /opt && \
    rm /tmp/ndk.zip

ENV ANDROID_NDK_HOME=/opt/android-ndk-r28c CC=clang-18 BAZEL_COMPILER=clang-18

WORKDIR /litert
RUN git init -q && \
    git fetch -q --depth 1 https://github.com/google-ai-edge/LiteRT.git "$LITERT_COMMIT" && \
    git checkout -q FETCH_HEAD && \
    sed -i "s/^    api_level = 26,$/    api_level = $MIN_SDK,/" WORKSPACE && \
    grep -q "^    api_level = $MIN_SDK,$" WORKSPACE

COPY litert/BUILD litert/letters_jni.cc app/src/main/assets/letters.tflite letters/

# LiteRT only enables the toolchains of the NDK for arm64.
RUN --mount=type=cache,target=/root/.cache \
    for target in android_arm64:arm64-v8a android_arm:armeabi-v7a android_x86_64:x86_64; do \
        bazel build --config="${target%:*}" --jobs="$JOBS" \
            --incompatible_enable_cc_toolchain_resolution \
            --incompatible_enable_android_toolchain_resolution \
            //letters:libletters.so && \
        install -D -m 644 bazel-bin/letters/libletters.so "/out/${target#*:}/libletters.so" || \
        exit 1; \
    done

FROM scratch
COPY --from=build /out /
