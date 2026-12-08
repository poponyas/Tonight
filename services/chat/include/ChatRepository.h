#pragma once

#include <cstdint>
#include <string>

#include <ChatMessage.h>

class ChatRepository{
private:
    std::string databaseUrl;
public:
    explicit ChatRepository(const std::string& databaseUrl);

    ChatMessage saveMessage(
        int64_t roomId, const std::string& userId, const std::string& text
    );
};