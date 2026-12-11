#pragma once

#include "recommendation.grpc.pb.h"

class RecommendationService final
    : public recommendation::RecommendationService::Service {
public:
    grpc::Status Rank(
        grpc::ServerContext* context,
        const recommendation::RankRequest* request,
        recommendation::RankResponse* response
    ) override;
};
