FROM ubuntu:26.04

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

ENV CHAT_ADDRESS=0.0.0.0:50051

ENV LANG=C.UTF-8
ENV LC_ALL=C.UTF-8

EXPOSE 50051

CMD ["/app/build/chat_server"]