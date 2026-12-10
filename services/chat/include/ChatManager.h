#pragma once

#include <unordered_map>
#include <queue>
#include <memory>
#include <cstdint>
#include <cstddef>
#include <mutex>
#include <condition_variable>

#include <grpcpp/grpcpp.h>
#include "chat.grpc.pb.h"

class ClientSession {
private:
    static constexpr std::size_t MaxQueueSize = 256;

    std::queue<chat::ServerEvent> messages;

    std::mutex mutex;
    std::condition_variable cv;

    bool closed = false;

    grpc::ServerContext* context;

public:
    explicit ClientSession(grpc::ServerContext* context);

    bool enqueue(const chat::ServerEvent& event);

    bool waitAndPop(chat::ServerEvent& event);

    void close();

    void cancel();
};

class ChatManager {
private:
    using SessionPtr = std::shared_ptr<ClientSession>;
    using Room = std::unordered_map<int64_t, SessionPtr>;

    std::unordered_map<int64_t, Room> rooms;

    std::mutex mutex;

    int64_t nextClientId = 1;

public:
    int64_t addClient(
        int64_t roomId,
        SessionPtr session
    );

    void removeClient(
        int64_t roomId,
        int64_t clientId
    );

    void broadcast(
        int64_t roomId,
        const chat::ServerEvent& event
    );
};