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
find_package(ICU REQUIRED COMPONENTS uc)

# Protobuf generation

set(PROTO_DIR ${CMAKE_CURRENT_SOURCE_DIR}/proto)
set(GENERATED_DIR ${CMAKE_CURRENT_BINARY_DIR}/generated)

foreach(proto_name chat recommendation)
    set(proto_file ${PROTO_DIR}/${proto_name}.proto)
    set(proto_sources
        ${GENERATED_DIR}/${proto_name}.pb.cc
        ${GENERATED_DIR}/${proto_name}.grpc.pb.cc
    )
    set(proto_headers
        ${GENERATED_DIR}/${proto_name}.pb.h
        ${GENERATED_DIR}/${proto_name}.grpc.pb.h
    )

    add_custom_command(
        OUTPUT ${proto_sources} ${proto_headers}
        COMMAND ${CMAKE_COMMAND} -E make_directory ${GENERATED_DIR}
        COMMAND $<TARGET_FILE:protobuf::protoc>
            --proto_path=${PROTO_DIR}
            --cpp_out=${GENERATED_DIR}
            --grpc_out=${GENERATED_DIR}
            --plugin=protoc-gen-grpc=$<TARGET_FILE:gRPC::grpc_cpp_plugin>
            ${proto_file}
        DEPENDS ${proto_file} protobuf::protoc gRPC::grpc_cpp_plugin
        VERBATIM
    )

    list(APPEND PROTO_SOURCES ${proto_sources})
    list(APPEND PROTO_HEADERS ${proto_headers})
endforeach()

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
    src/ProfanityFilter.cpp
    src/RecommendationService.cpp
)

target_include_directories(chat_server PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_link_libraries(chat_server PRIVATE
    chat_proto
    libpqxx::pqxx
    ICU::uc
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