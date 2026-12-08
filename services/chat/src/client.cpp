#include <thread>
#include <iostream>
#include <string>
#include <cstdint>
#include <limits>

#include <grpcpp/grpcpp.h>
#include "chat.grpc.pb.h"



int main(){
    auto channel = grpc::CreateChannel(
        "127.0.0.1:50051",
        grpc::InsecureChannelCredentials()
    );

    auto stub = chat::ChatService::NewStub(channel);

    grpc::ClientContext context;

    auto stream = stub -> Connect(&context);

    std::string userId;
    int64_t roomId;

    std::cout << "Enter userId: ";
    std::getline(std::cin, userId);

    std::cout << "Enter roomId: ";

    if (!(std::cin >> roomId) || roomId <= 0){
        std::cerr << "Invalid roomId\n";
        return 1;
    }

    std::cin.ignore(std::numeric_limits<std::streamsize>::max(), '\n');


    chat::ClientEvent joinEvent;

    auto* join = joinEvent.mutable_join();

    join -> set_user_id(userId);
    join -> set_room_id(roomId);

    if (!stream -> Write(joinEvent)){
        std::cerr << "Failed to join the room.\n";
        return 1; 
    }

    std::thread reader([&stream](){
        chat::ServerEvent event;

        while (stream -> Read(&event)){
            if (event.has_message()){
                const auto& message = event.message();

                std::cout << message.user_id() << ": " << message.text() << "\n";
            }
            else if (event.has_error()){
                std::cerr << "Error: " << event.error() << std::endl;
            }

            else if (event.has_joined()){
                std::cout << "Joined room successfully\n";
            }
        }
});

    std::string text;

    while (std::getline(std::cin, text)) {
        if (text == "/exit") {
            break;
        }

        if (text.empty()) {
            continue;
        }

        chat::ClientEvent event;

        event.mutable_send()->set_text(text);

        if (!stream->Write(event)) {
            std::cerr << "Failed to send message\n";
            break;
        }
    }

        stream->WritesDone();

    reader.join();

    grpc::Status status = stream->Finish();

    if (!status.ok()) {
        std::cerr << status.error_message()
                  << std::endl;
        return 1;
    }

    return 0;
}