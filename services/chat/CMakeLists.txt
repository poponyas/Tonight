cmake_minimum_required(VERSION 3.20)

project(TonightChat LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(libpqxx CONFIG QUIET)

if(NOT TARGET libpqxx::pqxx)
    find_package(PkgConfig REQUIRED)

    pkg_check_modules(PQXX REQUIRED
        IMPORTED_TARGET libpqxx
    )

    add_library(libpqxx::pqxx ALIAS PkgConfig::PQXX)
endif()

find_package(Protobuf CONFIG QUIET)

if(NOT Protobuf_FOUND)
    find_package(Protobuf REQUIRED)
endif()

find_package(gRPC CONFIG REQUIRED)
find_package(Threads REQUIRED)

# Protobuf generation

set(PROTO_DIR ${CMAKE_CURRENT_SOURCE_DIR}/proto)
set(PROTO_FILE ${PROTO_DIR}/chat.proto)
set(GENERATED_DIR ${CMAKE_CURRENT_BINARY_DIR}/generated)

set(PROTO_SOURCES
    ${GENERATED_DIR}/chat.pb.cc
    ${GENERATED_DIR}/chat.grpc.pb.cc
)

set(PROTO_HEADERS
    ${GENERATED_DIR}/chat.pb.h
    ${GENERATED_DIR}/chat.grpc.pb.h
)

add_custom_command(
    OUTPUT ${PROTO_SOURCES} ${PROTO_HEADERS}

    COMMAND ${CMAKE_COMMAND} -E make_directory
        ${GENERATED_DIR}

    COMMAND $<TARGET_FILE:protobuf::protoc>
        --proto_path=${PROTO_DIR}
        --cpp_out=${GENERATED_DIR}
        --grpc_out=${GENERATED_DIR}
        --plugin=protoc-gen-grpc=$<TARGET_FILE:gRPC::grpc_cpp_plugin>
        ${PROTO_FILE}

    DEPENDS
        ${PROTO_FILE}
        protobuf::protoc
        gRPC::grpc_cpp_plugin

    VERBATIM
)

add_library(chat_proto
    ${PROTO_SOURCES}
    ${PROTO_HEADERS}
)

target_include_directories(chat_proto PUBLIC
    ${GENERATED_DIR}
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