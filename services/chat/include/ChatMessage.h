#pragma once 


#include <cstdint>
#include <string>

struct ChatMessage{
    int64_t id = 0;
    int64_t roomId = 0;

    std::string userId;
    std::string text;
    std::string createdAt;
};