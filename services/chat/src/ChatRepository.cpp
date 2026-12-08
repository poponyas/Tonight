#include "ChatRepository.h"

#include <pqxx/pqxx>

ChatRepository::ChatRepository(
    const std::string& databaseUrl
) : databaseUrl(databaseUrl) {}

ChatMessage ChatRepository::saveMessage(
    int64_t roomId, const std::string& userId, const std::string& text
){
    pqxx::connection connection(databaseUrl);

    pqxx::work transaction(connection);

    auto result = transaction.exec_params(
        "insert into chat_messages "
        "(room_id, user_id, text) "
        "values ($1, $2, $3) "
        "returning id, created_at",
        roomId,
        userId,
        text
    );

    ChatMessage message;

    message.id = result[0]["id"].as<int64_t>();
    message.roomId = roomId;
    message.userId = userId;
    message.text = text;

    message.createdAt = result[0]["created_at"].as<std::string>();

    transaction.commit();

    return message;
}

