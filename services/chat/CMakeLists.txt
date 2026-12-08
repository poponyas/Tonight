cmake_minimum_required(VERSION 3.20)

project(TonightChat LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(Protobuf CONFIG REQUIRED)
find_package(gRPC CONFIG REQUIRED)

add_library(chat_proto
    generated/chat.pb.cc
    generated/chat.grpc.pb.cc
)

target_include_directories(chat_proto PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/generated
)

target_link_libraries(chat_proto PUBLIC
    protobuf::libprotobuf
    gRPC::grpc++
)

add_executable(chat_server src/server.cpp)
target_link_libraries(chat_server PRIVATE chat_proto)

add_executable(chat_client src/client.cpp)
target_link_libraries(chat_client PRIVATE chat_proto)