#include "RecommendationService.h"

#include <algorithm>
#include <cstdint>
#include <unordered_set>
#include <vector>

namespace {
struct RankedCandidate {
    std::int64_t id;
    bool sameCity;
    int matches;
};

bool comesBefore(const RankedCandidate& first, const RankedCandidate& second) {
    if (first.sameCity != second.sameCity) {
        return first.sameCity;
    }
    if (first.matches != second.matches) {
        return first.matches > second.matches;
    }
    return first.id < second.id;
}
}

grpc::Status RecommendationService::Rank(
    grpc::ServerContext* context,
    const recommendation::RankRequest* request,
    recommendation::RankResponse* response
) {
    if (request->city_id() <= 0 || request->limit() < 1 || request->limit() > 100) {
        return {grpc::StatusCode::INVALID_ARGUMENT, "Invalid city or limit"};
    }

    const std::unordered_set<std::int64_t> userInterests(
        request->interest_ids().begin(), request->interest_ids().end()
    );

    std::vector<RankedCandidate> ranked;
    ranked.reserve(request->candidates_size());
    for (const auto& candidate : request->candidates()) {
        if (context->IsCancelled()) {
            return {grpc::StatusCode::CANCELLED, "Ranking cancelled"};
        }

        std::unordered_set<std::int64_t> matches;
        for (auto interestId : candidate.interest_ids()) {
            if (userInterests.contains(interestId)) {
                matches.insert(interestId);
            }
        }
        ranked.push_back({
            candidate.activity_id(),
            candidate.city_id() == request->city_id(),
            static_cast<int>(matches.size()),
        });
    }

    std::sort(ranked.begin(), ranked.end(), comesBefore);

    const auto limit = static_cast<std::size_t>(request->limit());
    const auto count = std::min(ranked.size(), limit);
    for (std::size_t i = 0; i < count; ++i) {
        auto* item = response->add_items();
        item->set_activity_id(ranked[i].id);
        item->set_matched_interest_count(ranked[i].matches);
    }
    return grpc::Status::OK;
}
