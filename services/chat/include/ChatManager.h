#pragma once

#include <unordered_map>
#include <queue>
#include <memory>
#include <cstdint>
#include <mutex>
#include <condition_variable>

#include "chat.grpc.pb.h"

struct ClientSession{
    std::queue<chat::ServerEvent> messages;

    std::mutex mutex;
    std::condition_variable cv;

    bool closed = false;
};

class ChatManager{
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
        int64_t roomId, int64_t clientId
    );
    
    void broadcast(
        int64_t roomId, const chat::ServerEvent& event
    );
};