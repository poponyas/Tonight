#include <thread>
#include <iostream>
#include <string>
#include <cstdint>
#include <limits>
#include <sstream>
#include <chrono>

#include <grpcpp/grpcpp.h>

#include "chat.grpc.pb.h"

void printMessage(const chat::ChatMessage& message){
    std::cout << "[" << message.id() << "] "
              << "[" << message.created_at() << "] "
              << message.user_id() << ": "
              << message.text() << std::endl;
}

int main(){
    auto channel = grpc::CreateChannel(
        "127.0.0.1:50051",
        grpc::InsecureChannelCredentials()
    );

    auto stub = chat::ChatService::NewStub(channel);

    std::string userId;
    int64_t roomId;

    std::cout << "Enter userId: ";
    std::getline(std::cin, userId);

    std::cout << "Enter roomId: ";

    if(!(std::cin >> roomId) || roomId <= 0){
        std::cerr << "Invalid roomId\n";
        return 1;
    }

    std::cin.ignore(
        std::numeric_limits<std::streamsize>::max(),
        '\n'
    );

    grpc::ClientContext context;

    auto stream = stub->Connect(&context);

    chat::ClientEvent joinEvent;

    auto* join = joinEvent.mutable_join();

    join->set_user_id(userId);
    join->set_room_id(roomId);

    if(!stream->Write(joinEvent)){
        std::cerr << "Failed to join the room\n";
        stream->WritesDone();
        stream->Finish();
        return 1;
    }

    std::thread reader([&stream](){
        chat::ServerEvent event;

        while(stream->Read(&event)){
            if(event.has_message()){
                printMessage(event.message());
            }
            else if(event.has_error()){
                std::cerr << "Error: "
                          << event.error()
                          << std::endl;
            }
            else if(event.has_joined()){
                std::cout << "Joined room successfully\n";
            }
        }

        std::cout << "Stream closed\n";
    });

    std::cout << "Commands:\n"
              << "/history <limit> <before_id>\n"
              << "/exit\n";

    std::string text;
    bool exiting = false;

    while(std::getline(std::cin, text)){
        if(text == "/exit"){
            exiting = true;
            break;
        }

        if(text == "/history" ||
           text.starts_with("/history ")){

            std::istringstream input(text);

            std::string command;
            int32_t limit = 3;
            int64_t beforeId = 0;

            input >> command;

            input >> std::ws;

            if(!input.eof()){
                if(!(input >> limit)){
                    std::cerr << "Invalid limit\n";
                    continue;
                }

                input >> std::ws;

                if(!input.eof() && !(input >> beforeId)){
                    std::cerr << "Invalid before_id\n";
                    continue;
                }
            }

            chat::HistoryRequest request;
            chat::HistoryResponse response;

            request.set_room_id(roomId);
            request.set_limit(limit);
            request.set_before_id(beforeId);

            grpc::ClientContext historyContext;

            historyContext.set_deadline(
                std::chrono::system_clock::now() +
                std::chrono::seconds(15)
            );

            grpc::Status status = stub->GetHistory(
                &historyContext,
                request,
                &response
            );

            if(!status.ok()){
                std::cerr << "History error: "
                          << status.error_message()
                          << std::endl;

                continue;
            }

            std::cout << "\n--- History ---\n";

            for(const auto& message : response.messages()){
                printMessage(message);
            }

            std::cout << "has_more: "
                      << std::boolalpha
                      << response.has_more()
                      << std::endl;

            std::cout << "next_before_id: "
                      << response.next_before_id()
                      << std::endl;

            std::cout << "---------------\n";

            continue;
        }

        chat::ClientEvent event;

        event.mutable_send()->set_text(text);

        if(!stream->Write(event)){
            std::cerr << "Failed to send message\n";
            break;
        }
    }

    stream->WritesDone();

    reader.join();

    grpc::Status status = stream->Finish();

    if(!status.ok()){
        if(exiting &&
           status.error_code() == grpc::StatusCode::CANCELLED){
            return 0;
        }

        std::cerr << status.error_message()
                  << std::endl;

        return 1;
    }

    return 0;
}