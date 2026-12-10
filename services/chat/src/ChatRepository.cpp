#include "ChatRepository.h"

#include <pqxx/pqxx>
#include <stdexcept>
#include <utility>

ChatRepository::ChatRepository(
    const std::string& databaseUrl
) : databaseUrl(databaseUrl){
    this->databaseUrl +=
        databaseUrl.find('?') == std::string::npos
        ? "?connect_timeout=5"
        : "&connect_timeout=5";
}

ChatMessage ChatRepository::saveMessage(
    int64_t roomId,
    const std::string& userId,
    const std::string& text
){
    pqxx::connection connection(databaseUrl);
    pqxx::work transaction(connection);

    transaction.exec("set local statement_timeout = '5s'");
    transaction.exec("set local lock_timeout = '2s'");

    auto result = transaction.exec(
        "insert into chat_messages "
        "(room_id, user_id, text) "
        "values ($1, $2, $3) "
        "returning id, created_at",
        pqxx::params{roomId, userId, text}
    );

    ChatMessage message;

    message.id = result[0]["id"].as<int64_t>();
    message.roomId = roomId;
    message.userId = userId;
    message.text = text;
    message.createdAt =
        result[0]["created_at"].as<std::string>();

    transaction.commit();

    return message;
}

std::vector<ChatMessage> ChatRepository::getHistory(
    int64_t roomId,
    int64_t beforeId,
    int32_t limit
){
    if(roomId <= 0 || beforeId < 0 ||
       limit < 1 || limit > 101){
        throw std::invalid_argument(
            "Invalid history parameters"
        );
    }

    pqxx::connection connection(databaseUrl);
    pqxx::work transaction(connection);

    transaction.exec("set local statement_timeout = '5s'");
    transaction.exec("set local lock_timeout = '2s'");

    auto result = transaction.exec(
        "select id, room_id, user_id, text, created_at "
        "from chat_messages "
        "where room_id = $1 "
        "and ($2 = 0 or id < $2) "
        "order by id desc "
        "limit $3",
        pqxx::params{roomId, beforeId, limit}
    );

    std::vector<ChatMessage> messages;

    messages.reserve(result.size());

    for(const auto& row : result){
        ChatMessage message;

        message.id = row["id"].as<int64_t>();
        message.roomId = row["room_id"].as<int64_t>();
        message.userId = row["user_id"].as<std::string>();
        message.text = row["text"].as<std::string>();
        message.createdAt =
            row["created_at"].as<std::string>();

        messages.push_back(std::move(message));
    }

    transaction.commit();

    return messages;
}