#include <iostream>
#include <memory>
#include <string>
#include <cstdint>

#include <thread>
#include <utility>
#include "ChatManager.h"


#include <grpcpp/grpcpp.h>
#include "chat.grpc.pb.h"

class ChatServiceImpl final : public chat::ChatService::Service {
private:
    ChatManager manager;

public:
    grpc::Status Connect(
        grpc::ServerContext* context,
        grpc::ServerReaderWriter<
            chat::ServerEvent,
            chat::ClientEvent
        >* stream
    ) override {

        std::string user_id;
        int64_t room_id = 0;
        int64_t client_id = 0;
        bool joined = false;

        auto session = std::make_shared<ClientSession>();

        auto enqueue = [&session](const chat::ServerEvent& event) {
            {
                std::lock_guard<std::mutex> lock(session->mutex);

                if (session->closed) {
                    return;
                }

                session->messages.push(event);
            }

            session->cv.notify_one();
        };

        std::thread writer([&]() {
            while (true) {
                chat::ServerEvent response;

                {
                    std::unique_lock<std::mutex> lock(
                        session->mutex
                    );

                    session->cv.wait(lock, [&]() {
                        return session->closed ||
                               !session->messages.empty();
                    });

                    if (session->closed &&
                        session->messages.empty()) {
                        break;
                    }

                    response = std::move(
                        session->messages.front()
                    );

                    session->messages.pop();
                }

                if (!stream->Write(response)) {
                    {
                        std::lock_guard<std::mutex> lock(
                            session->mutex
                        );

                        session->closed = true;
                    }

                    context->TryCancel();
                    break;
                }
            }
        });

        chat::ClientEvent event;

        while (stream->Read(&event)) {

            chat::ServerEvent response;

            if (event.has_join()) {

                if (joined) {
                    response.set_error("Already joined");
                    enqueue(response);
                    continue;
                }

                if (event.join().user_id().empty() ||
                    event.join().room_id() <= 0) {

                    response.set_error("Invalid user or room");
                    enqueue(response);
                    continue;
                }

                user_id = event.join().user_id();
                room_id = event.join().room_id();

                response.set_joined(true);
                enqueue(response);

                client_id = manager.addClient(
                    room_id,
                    session
                );

                joined = true;

                std::cout << user_id
                          << " joined room "
                          << room_id << std::endl;
            }

            else if (event.has_send()) {

                if (!joined) {
                    response.set_error("Join a room first");
                    enqueue(response);
                    continue;
                }

                if (event.send().text().empty()) {
                    response.set_error("Empty message");
                    enqueue(response);
                    continue;
                }

                auto* message = response.mutable_message();

                message->set_user_id(user_id);
                message->set_room_id(room_id);
                message->set_text(event.send().text());

                manager.broadcast(room_id, response);
            }

            else {
                response.set_error("Unknown event");
                enqueue(response);
            }
        }

        {
            std::lock_guard<std::mutex> lock(session->mutex);
            session->closed = true;
        }

        if (joined) {
            manager.removeClient(room_id, client_id);

            std::cout << user_id
                      << " disconnected" << std::endl;
        }

        session->cv.notify_one();

        writer.join();

        return grpc::Status::OK;
    }
};

int main() {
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

    if (!server) {
        std::cerr << "Failed to start server\n";
        return 1;
    }

    std::cout << "Server listening on "
              << address << std::endl;

    server->Wait();

    return 0;
}