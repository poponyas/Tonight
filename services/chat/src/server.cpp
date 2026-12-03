#include <iostream>
#include <memory>
#include <string>

#include <grpcpp/grpcpp.h>
#include "chat.grpc.pb.h"

class ChatServiceImpl final : public chat::ChatService::Service {
public:
    grpc::Status Connect(
        grpc::ServerContext* context,
        grpc::ServerReaderWriter<
            chat::ChatMessage,
            chat::ChatMessage
        >* stream
    ) override {

        chat::ChatMessage message;

        while (stream->Read(&message)) {
            std::cout << message.user_id()
                      << ": "
                      << message.text()
                      << std::endl;

            if (!stream->Write(message)) {
                break;
            }
        }

        return grpc::Status::OK;
    }
};


int main(){
    const std::string address = "127.0.0.1:50051";

    ChatServiceImpl service;

    grpc::ServerBuilder builder;

    builder.AddListeningPort(
        address,
        grpc::InsecureServerCredentials()
    );

    builder.RegisterService(&service);

    std::unique_ptr<grpc::Server> server(
        builder.BuildAndStart()
    );

    if (!server){
        std::cerr << "Failed to start server\n";
        return 1;
    }

    std::cout << "Server listening on "
              << address << std::endl;

    server->Wait();

    return 0;
}