#include <iostream>
#include <memory>
#include <string>
#include <cstdint>

#include <thread>
#include <utility>
#include "ChatManager.h"
#include "ChatRepository.h"

#include <cstdlib>
#include <exception>
#include <grpcpp/grpcpp.h>
#include "chat.grpc.pb.h"

class ChatServiceImpl final : public chat::ChatService::Service {
private:
    ChatManager manager;
    ChatRepository repository;

public:

    explicit ChatServiceImpl(const std::string& databaseUrl)
        : repository(databaseUrl) {
    }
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

                try {
                    repository.saveMessage(
                    room_id,
                    user_id,
                    event.send().text()
                    );
                } catch (const std::exception& e) {
                    std::cerr << "Database error: "
                            << e.what() << std::endl;

                    response.set_error("Failed to save message");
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

    const char* databaseUrl = std::getenv("DATABASE_URL");

    if (databaseUrl == nullptr || *databaseUrl == '\0') {
    std::cerr << "DATABASE_URL is not set" << std::endl;
    return 1;
    }

    ChatServiceImpl service(databaseUrl);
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