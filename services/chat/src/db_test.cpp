#include <iostream>
#include <cstdlib>
#include <pqxx/pqxx>

int main() {
    try {
        const char* url = std::getenv("DATABASE_URL");

        if (url == nullptr) {
            std::cerr << "DATABASE_URL is not set\n";
            return 1;
        }

        pqxx::connection connection(url);
        pqxx::work transaction(connection);

        auto result = transaction.exec(
            "select current_database()"
        );

        std::cout << result[0][0].as<std::string>() << '\n';

        transaction.commit();
    }
    catch (const std::exception& e) {
        std::cerr << e.what() << '\n';
        return 1;
    }

    return 0;
}