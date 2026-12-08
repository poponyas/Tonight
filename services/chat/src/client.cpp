#include <thread>
#include <iostream>
#include <string>


#include <grpcpp/grpcpp.h>
#include <chat.grpc.pb.h>

int main(){
    auto channel = grpc::CreateChannel(
        "127.0.0.1:50051",
        grpc::InsecureChannelCredentials()
    );

    auto stub = chat::ChatService::NewStub(channel);
    grpc::ClientContext context;

    auto stream = stub -> Connect(&context);

    std::string username;
    std::cout << "Enter username: ";
    std::getline(std::cin, username);

    std::thread reader([&stream](){
        chat::ChatMessage message;

        while (stream -> Read(&message)){
            std::cout << message.user_id()
                      << ": "
                      << message.text()
                      << std::endl;
        }
    });

    std::string text;

    while (std::getline(std::cin, text)){
        chat::ChatMessage message;

        message.set_user_id(username);
        message.set_room_id(1);
        message.set_text(text);

        if (!stream->Write(message)){
            std::cerr << "Failed to send message";
            break;
        }
    }

    stream->WritesDone();
    reader.join();

    grpc::Status status = stream -> Finish();

    if (!status.ok()){
        std::cerr << status.error_message() << std::endl;
        return 1;
    }

    return 0;
}