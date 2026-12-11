#pragma once

#include <cstddef>
#include <string>
#include <unordered_set>

class ProfanityFilter {
public:
    explicit ProfanityFilter(const std::string& csvPath);

    bool containsBlockedWord(const std::string& text) const;

private:
    std::unordered_set<std::string> blockedWords;
    std::size_t longestBlockedWord = 0;
};
