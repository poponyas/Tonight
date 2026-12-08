
cmake_minimum_required(VERSION 3.20)

project(TonightChat LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(libpqxx CONFIG REQUIRED)
find_package(Protobuf CONFIG REQUIRED)
find_package(gRPC CONFIG REQUIRED)
find_package(Threads REQUIRED)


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

# Server

add_executable(chat_server
    src/server.cpp
    src/ChatManager.cpp
    src/ChatRepository.cpp
)

target_include_directories(chat_server PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_link_libraries(chat_server PRIVATE
    chat_proto
    libpqxx::pqxx
    Threads::Threads
)

# Client

add_executable(chat_client
    src/client.cpp
)

target_link_libraries(chat_client PRIVATE
    chat_proto
    Threads::Threads
)

# Database test

add_executable(db_test
    src/db_test.cpp
)

target_link_libraries(db_test PRIVATE
    libpqxx::pqxx
)
