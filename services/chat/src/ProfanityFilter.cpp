#include "ProfanityFilter.h"

#include <algorithm>
#include <fstream>
#include <stdexcept>
#include <vector>

#include <unicode/uchar.h>
#include <unicode/unistr.h>

namespace {

UChar32 normalizeLetter(UChar32 letter) {
    letter = u_tolower(letter);
    switch (letter) {
        case U'a': return U'а';
        case U'c': return U'с';
        case U'e': return U'е';
        case U'k': return U'к';
        case U'o': return U'о';
        case U'p': return U'р';
        case U'x': return U'х';
        case U'y': return U'у';
        default: return letter;
    }
}

std::string toUtf8(const icu::UnicodeString& word) {
    std::string text;
    word.toUTF8String(text);
    return text;
}

} // namespace

ProfanityFilter::ProfanityFilter(const std::string& csvPath) {
    std::ifstream dictionary(csvPath);
    if (!dictionary) {
        throw std::runtime_error("Cannot open profanity dictionary: " + csvPath);
    }

    std::string line;
    std::getline(dictionary, line);
    if (line.ends_with('\r')) {
        line.pop_back();
    }
    if (line.starts_with("\xEF\xBB\xBF")) {
        line.erase(0, 3);
    }
    if (line != "word" && line != "\"word\"") {
        throw std::runtime_error("Expected a single word column in: " + csvPath);
    }

    while (std::getline(dictionary, line)) {
        if (line.ends_with('\r')) {
            line.pop_back();
        }
        if (line.size() >= 2 && line.front() == '"' && line.back() == '"') {
            line = line.substr(1, line.size() - 2);
        }

        auto word = icu::UnicodeString::fromUTF8(line);
        icu::UnicodeString normalized;
        for (int32_t i = 0; i < word.length();) {
            UChar32 letter = word.char32At(i);
            i += U16_LENGTH(letter);
            if (!u_isalnum(letter)) {
                normalized.remove();
                break;
            }
            normalized.append(normalizeLetter(letter));
        }
        if (!normalized.isEmpty()) {
            blockedWords.insert(toUtf8(normalized));
            longestBlockedWord = std::max(
                longestBlockedWord, static_cast<std::size_t>(normalized.countChar32())
            );
        }
    }

    if (dictionary.bad() || blockedWords.empty()) {
        throw std::runtime_error("Cannot load profanity dictionary: " + csvPath);
    }
}

bool ProfanityFilter::containsBlockedWord(const std::string& text) const {
    const auto message = icu::UnicodeString::fromUTF8(text);
    icu::UnicodeString word;
    std::vector<UChar32> separatedLetters;

    auto checkSeparatedLetters = [&]() {
        for (std::size_t start = 0; start + 1 < separatedLetters.size(); ++start) {
            icu::UnicodeString joined;
            joined.append(separatedLetters[start]);
            const auto length = std::min(longestBlockedWord, separatedLetters.size() - start);
            for (std::size_t offset = 1; offset < length; ++offset) {
                joined.append(separatedLetters[start + offset]);
                if (blockedWords.contains(toUtf8(joined))) {
                    return true;
                }
            }
        }
        separatedLetters.clear();
        return false;
    };

    auto finishWord = [&]() {
        if (word.isEmpty()) {
            return false;
        }
        if (blockedWords.contains(toUtf8(word))) {
            return true;
        }

        const UChar32 firstLetter = word.char32At(0);
        const bool singleLetter = word.length() == U16_LENGTH(firstLetter) &&
                                  u_isalpha(firstLetter);
        word.remove();

        if (singleLetter) {
            separatedLetters.push_back(firstLetter);
            return false;
        }
        return checkSeparatedLetters();
    };

    for (int32_t i = 0; i < message.length();) {
        const UChar32 letter = message.char32At(i);
        i += U16_LENGTH(letter);

        if (u_isalnum(letter)) {
            word.append(normalizeLetter(letter));
            continue;
        }

        if (finishWord()) {
            return true;
        }
        if (letter != U'.' && !u_isUWhiteSpace(letter) && checkSeparatedLetters()) {
            return true;
        }
    }
    return finishWord() || checkSeparatedLetters();
}
