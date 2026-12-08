#include <ChatManager.h>
#include <vector>

int64_t ChatManager::addClient(
    int64_t roomId, SessionPtr session
)   {
    std::lock_guard<std::mutex> lock(mutex);
    int64_t clientId = nextClientId++;

    rooms[roomId][clientId] = session;

    return clientId;
}

void ChatManager::removeClient(
    int64_t roomId, int64_t clientId
) {
    std::lock_guard<std::mutex> lock(mutex);

    auto roomIt = rooms.find(roomId);

    if (roomIt == rooms.end()){
        return;
    }

    roomIt -> second.erase(clientId);

    if (roomIt -> second.empty()){
        rooms.erase(roomIt);
    }
}

void ChatManager::broadcast(
    int64_t roomId, const chat::ServerEvent& event){
        std::vector<SessionPtr> sessions;

        {
            std::lock_guard<std::mutex> lock(mutex);

            auto roomIt = rooms.find(roomId);

            if (roomIt == rooms.end()){
                return;
            }

            for (const auto& [id, session] : roomIt -> second){
                sessions.push_back(session);
            }
        }

        for (const auto& session : sessions){
        {
            std::lock_guard<std::mutex> lock(session->mutex);

            if (session->closed){
                continue;
            }

            session->messages.push(event);
        }
        session->cv.notify_one();
    }
}