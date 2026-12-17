FROM ubuntu:26.04 AS build

RUN apt-get update && apt-get install -y \
    build-essential \
    cmake \
    pkg-config \
    libgrpc++-dev \
    protobuf-compiler \
    protobuf-compiler-grpc \
    libprotobuf-dev \
    libpqxx-dev \
    libicu-dev \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY CMakeLists.txt .
COPY proto/ proto/
COPY include/ include/
COPY src/ src/
COPY profanity.csv .

RUN cmake -S . -B build \
    -DCMAKE_BUILD_TYPE=Release \
    && cmake --build build --target chat_server -j2

FROM ubuntu:26.04

RUN apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates \
    libgrpc++1.51t64 \
    libprotobuf32t64 \
    libpqxx-7.10 \
    libicu78 \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 tonight \
    && useradd --uid 10001 --gid tonight --no-create-home tonight

WORKDIR /app
COPY --from=build /app/build/chat_server /usr/local/bin/chat_server
COPY --from=build /app/profanity.csv /app/profanity.csv

ENV CHAT_ADDRESS=0.0.0.0:50051
ENV LANG=C.UTF-8
ENV LC_ALL=C.UTF-8

USER 10001:10001
EXPOSE 50051

CMD ["/usr/local/bin/chat_server"]
