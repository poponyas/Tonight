#pragma once

#include <cstdint>
#include <string>
#include <vector>

#include "ChatMessage.h"

class ChatRepository{
private:
    std::string databaseUrl;

public:
    explicit ChatRepository(const std::string& databaseUrl);

    ChatMessage saveMessage(
        int64_t roomId,
        const std::string& userId,
        const std::string& text
    );

    std::vector<ChatMessage> getHistory(
        int64_t roomId,
        int64_t beforeId,
        int32_t limit
    );
};