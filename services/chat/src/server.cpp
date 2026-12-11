#include <iostream>
#include <memory>
#include <string>
#include <cstdint>
#include <thread>
#include <cstdlib>
#include <exception>

#include <grpcpp/grpcpp.h>

#include "ChatManager.h"
#include "ChatRepository.h"
#include "ProfanityFilter.h"
#include "RecommendationService.h"
#include "chat.grpc.pb.h"

class ChatServiceImpl final : public chat::ChatService::Service{
private:
    ChatManager manager;
    ChatRepository repository;
    ProfanityFilter profanityFilter;

    static void fillMessage(
        const ChatMessage& source,
        chat::ChatMessage* target
    ){
        target->set_id(source.id);
        target->set_room_id(source.roomId);
        target->set_user_id(source.userId);
        target->set_text(source.text);
        target->set_created_at(source.createdAt);
    }

    static bool isValidText(const std::string& text){
        if(text.empty() || text.size() > 16000){
            return false;
        }

        if(text.find_first_not_of(" \t\r\n") ==
           std::string::npos){
            return false;
        }

        std::size_t count = 0;

        for(unsigned char byte : text){
            if((byte & 0xC0) != 0x80){
                ++count;
            }

            if(count > 4000){
                return false;
            }
        }

        return true;
    }

public:
    ChatServiceImpl(
        const std::string& databaseUrl,
        const std::string& profanityCsv
    ) : repository(databaseUrl), profanityFilter(profanityCsv){}

    grpc::Status Connect(
        grpc::ServerContext* context,
        grpc::ServerReaderWriter<
            chat::ServerEvent,
            chat::ClientEvent
        >* stream
    ) override{
        std::string user_id;

        int64_t room_id = 0;
        int64_t client_id = 0;

        bool joined = false;

        auto session =
            std::make_shared<ClientSession>(context);

        std::thread writer([&](){
            try{
                chat::ServerEvent response;

                while(session->waitAndPop(response)){
                    if(!stream->Write(response)){
                        session->cancel();
                        break;
                    }
                }
            }
            catch(...){
                session->cancel();
            }
        });

        chat::ClientEvent event;

        try{
            while(stream->Read(&event)){
                chat::ServerEvent response;

                if(event.has_join()){
                    if(joined){
                        response.set_error("Already joined");
                        session->enqueue(response);
                        continue;
                    }

                    if(event.join().user_id().empty() ||
                       event.join().room_id() <= 0){
                        response.set_error(
                            "Invalid user or room"
                        );

                        session->enqueue(response);
                        continue;
                    }

                    user_id = event.join().user_id();
                    room_id = event.join().room_id();

                    response.set_joined(true);

                    if(!session->enqueue(response)){
                        break;
                    }

                    client_id = manager.addClient(
                        room_id, session
                    );

                    joined = true;

                    std::cout << user_id
                              << " joined room "
                              << room_id << std::endl;
                }

                else if(event.has_send()){
                    if(!joined){
                        response.set_error(
                            "Join a room first"
                        );

                        session->enqueue(response);
                        continue;
                    }

                    const auto& text = event.send().text();

                    if(!isValidText(text)){
                        response.set_error(
                            "Invalid message text"
                        );

                        session->enqueue(response);
                        continue;
                    }

                    if(profanityFilter.containsBlockedWord(text)){
                        response.set_error("Message contains a blocked word");
                        session->enqueue(response);
                        continue;
                    }

                    try{
                        ChatMessage savedMessage =
                            repository.saveMessage(
                                room_id,
                                user_id,
                                text
                            );

                        fillMessage(
                            savedMessage,
                            response.mutable_message()
                        );

                        manager.broadcast(room_id, response);
                    }
                    catch(const std::exception& e){
                        std::cerr << "Database error: "
                                  << e.what() << std::endl;

                        session->cancel();
                        break;
                    }
                }

                else{
                    response.set_error("Unknown event");
                    session->enqueue(response);
                }
            }
        }
        catch(const std::exception& e){
            std::cerr << "Session error: "
                      << e.what() << std::endl;
        }
        catch(...){
            std::cerr << "Unknown session error"
                      << std::endl;
        }

        session->cancel();

        if(joined){
            manager.removeClient(room_id, client_id);
        }

        writer.join();

        session->close();

        if(joined){
            std::cout << user_id
                      << " disconnected" << std::endl;
        }

        return grpc::Status(
            grpc::StatusCode::CANCELLED,
            "Session closed"
        );
    }

    grpc::Status GetHistory(
        grpc::ServerContext* context,
        const chat::HistoryRequest* request,
        chat::HistoryResponse* response
    ) override{
        int64_t roomId = request->room_id();
        int64_t beforeId = request->before_id();
        int32_t limit = request->limit();

        if(limit == 0){
            limit = 50;
        }

        if(roomId <= 0 || beforeId < 0 ||
           limit < 1 || limit > 100){
            return grpc::Status(
                grpc::StatusCode::INVALID_ARGUMENT,
                "Invalid history parameters"
            );
        }

        try{
            auto messages = repository.getHistory(
                roomId,
                beforeId,
                limit + 1
            );

            bool hasMore =
                messages.size() >
                static_cast<std::size_t>(limit);

            if(hasMore){
                messages.pop_back();
            }

            for(const auto& message : messages){
                fillMessage(
                    message,
                    response->add_messages()
                );
            }

            response->set_has_more(hasMore);

            if(hasMore && !messages.empty()){
                response->set_next_before_id(
                    messages.back().id
                );
            }

            return grpc::Status::OK;
        }
        catch(const std::exception& e){
            std::cerr << "History error: "
                      << e.what() << std::endl;

            return grpc::Status(
                grpc::StatusCode::UNAVAILABLE,
                "Failed to load history"
            );
        }
    }
};

int main() try{
    const char* databaseUrl =
        std::getenv("DATABASE_URL");

    const char* serverAddress =
        std::getenv("CHAT_ADDRESS");

    if(databaseUrl == nullptr || *databaseUrl == '\0'){
        std::cerr << "DATABASE_URL is not set"
                  << std::endl;

        return 1;
    }

    const std::string address =
        serverAddress != nullptr && *serverAddress != '\0'
        ? serverAddress
        : "0.0.0.0:50051";

    const char* profanityCsv = std::getenv("PROFANITY_CSV");
    ChatServiceImpl service(
        databaseUrl,
        profanityCsv != nullptr && *profanityCsv != '\0' ? profanityCsv : "profanity.csv"
    );
    RecommendationService recommendations;

    grpc::ServerBuilder builder;

    builder.AddListeningPort(
        address,
        grpc::InsecureServerCredentials()
    );

    builder.RegisterService(&service);
    builder.RegisterService(&recommendations);

    std::unique_ptr<grpc::Server> server(
        builder.BuildAndStart()
    );

    if(!server){
        std::cerr << "Failed to start server"
                  << std::endl;

        return 1;
    }

    std::cout << "Server listening on "
              << address << std::endl;

    server->Wait();

    return 0;
}
catch(const std::exception& e){
    std::cerr << "Failed to start chat server: " << e.what() << std::endl;
    return 1;
}
