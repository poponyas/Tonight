#include "ChatManager.h"

#include <vector>
#include <utility>

ClientSession::ClientSession(
    grpc::ServerContext* context
) : context(context) {}

bool ClientSession::enqueue(
    const chat::ServerEvent& event
) {
    {
        std::lock_guard<std::mutex> lock(mutex);

        if (closed) {
            return false;
        }

        if (messages.size() < MaxQueueSize) {
            messages.push(event);
            cv.notify_one();

            return true;
        }

        closed = true;

        if (context != nullptr) {
            context->TryCancel();
        }
    }

    cv.notify_all();

    return false;
}

bool ClientSession::waitAndPop(
    chat::ServerEvent& event
) {
    std::unique_lock<std::mutex> lock(mutex);

    cv.wait(lock, [this]() {
        return closed || !messages.empty();
    });

    if (closed) {
        return false;
    }

    event = std::move(messages.front());
    messages.pop();

    return true;
}

void ClientSession::close() {
    {
        std::lock_guard<std::mutex> lock(mutex);

        closed = true;
        context = nullptr;
    }

    cv.notify_all();
}

void ClientSession::cancel() {
    {
        std::lock_guard<std::mutex> lock(mutex);

        closed = true;

        if (context != nullptr) {
            context->TryCancel();
        }
    }

    cv.notify_all();
}

int64_t ChatManager::addClient(
    int64_t roomId,
    SessionPtr session
) {
    std::lock_guard<std::mutex> lock(mutex);

    int64_t clientId = nextClientId++;

    rooms[roomId][clientId] = session;

    return clientId;
}

void ChatManager::removeClient(
    int64_t roomId,
    int64_t clientId
) {
    std::lock_guard<std::mutex> lock(mutex);

    auto roomIt = rooms.find(roomId);

    if (roomIt == rooms.end()) {
        return;
    }

    roomIt->second.erase(clientId);

    if (roomIt->second.empty()) {
        rooms.erase(roomIt);
    }
}

void ChatManager::broadcast(
    int64_t roomId,
    const chat::ServerEvent& event
) {
    std::vector<SessionPtr> sessions;

    {
        std::lock_guard<std::mutex> lock(mutex);

        auto roomIt = rooms.find(roomId);

        if (roomIt == rooms.end()) {
            return;
        }

        for (const auto& [id, session] : roomIt->second) {
            sessions.push_back(session);
        }
    }

    for (const auto& session : sessions) {
        session->enqueue(event);
    }
}