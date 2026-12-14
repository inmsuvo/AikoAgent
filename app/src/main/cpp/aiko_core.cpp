#include "aiko_core.h"

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdlib>
#include <sstream>
#include <unordered_map>
#include <unordered_set>

namespace aiko {

namespace {

static std::string trim(const std::string& s) {
    size_t start = 0;
    while (start < s.size() && std::isspace(static_cast<unsigned char>(s[start]))) {
        start++;
    }
    size_t end = s.size();
    while (end > start && std::isspace(static_cast<unsigned char>(s[end - 1]))) {
        end--;
    }
    return s.substr(start, end - start);
}

static std::string shortClassName(const std::string& full) {
    size_t dot = full.rfind('.');
    if (dot == std::string::npos || dot + 1 >= full.size()) {
        return full;
    }
    return full.substr(dot + 1);
}

static std::string escapeInline(const std::string& s, size_t maxLen) {
    std::string out;
    out.reserve(std::min(s.size(), maxLen));
    for (char c : s) {
        if (out.size() >= maxLen) break;
        if (c == '\n' || c == '\r' || c == '\t') {
            out.push_back(' ');
        } else if (c == '"') {
            out.push_back('\'');
        } else {
            out.push_back(c);
        }
    }
    return trim(out);
}

static std::vector<std::string> splitTab(const std::string& line) {
    std::vector<std::string> parts;
    size_t pos = 0;
    while (pos <= line.size()) {
        size_t next = line.find('\t', pos);
        if (next == std::string::npos) {
            parts.push_back(line.substr(pos));
            break;
        }
        parts.push_back(line.substr(pos, next - pos));
        pos = next + 1;
    }
    return parts;
}

static std::vector<std::string> tokenizeLower(const std::string& text) {
    std::vector<std::string> tokens;
    std::string cur;
    for (unsigned char c : text) {
        if (std::isalnum(c)) {
            cur.push_back(static_cast<char>(std::tolower(c)));
        } else if (!cur.empty()) {
            if (cur.size() >= 2) {
                tokens.push_back(cur);
            }
            cur.clear();
        }
    }
    if (cur.size() >= 2) {
        tokens.push_back(cur);
    }
    return tokens;
}

static int parseIntSafe(const std::string& s) {
    if (s.empty()) return 0;
    return std::atoi(s.c_str());
}

}

std::string pruneAndFormatA11yTree(
    const std::string& rawSerializedNodes,
    int screenWidth,
    int screenHeight,
    int maxNodes
) {
    if (rawSerializedNodes.empty()) return "";
    if (maxNodes <= 0) maxNodes = 80;

    std::vector<RawA11yNode> kept;
    std::unordered_set<std::string> seenSignatures;

    size_t pos = 0;
    while (pos < rawSerializedNodes.size()) {
        size_t nl = rawSerializedNodes.find('\n', pos);
        std::string line = (nl == std::string::npos)
            ? rawSerializedNodes.substr(pos)
            : rawSerializedNodes.substr(pos, nl - pos);
        pos = (nl == std::string::npos) ? rawSerializedNodes.size() : nl + 1;

        if (line.empty()) continue;
        std::vector<std::string> cols = splitTab(line);
        if (cols.size() < 13) continue;

        RawA11yNode n;
        n.className = shortClassName(cols[0]);
        n.text = escapeInline(cols[1], 72);
        n.contentDesc = escapeInline(cols[2], 72);
        n.viewId = escapeInline(cols[3], 40);
        n.left = parseIntSafe(cols[4]);
        n.top = parseIntSafe(cols[5]);
        n.right = parseIntSafe(cols[6]);
        n.bottom = parseIntSafe(cols[7]);
        n.clickable = (cols[8] == "1");
        n.editable = (cols[9] == "1");
        n.scrollable = (cols[10] == "1");
        n.checkable = (cols[11] == "1");
        n.checked = (cols[12] == "1");
        n.visible = (cols.size() < 14 || cols[13] != "0");

        if (!n.visible) continue;
        int w = n.right - n.left;
        int h = n.bottom - n.top;
        if (w <= 2 || h <= 2) continue;
        if (screenWidth > 0 && (n.right <= 0 || n.left >= screenWidth)) continue;
        if (screenHeight > 0 && (n.bottom <= 0 || n.top >= screenHeight)) continue;

        bool interactive = n.clickable || n.editable || n.scrollable || n.checkable;
        bool hasLabel = !n.text.empty() || !n.contentDesc.empty();
        if (!interactive && !hasLabel) continue;

        int cx = (n.left + n.right) / 2;
        int cy = (n.top + n.bottom) / 2;
        std::string label = !n.text.empty() ? n.text : n.contentDesc;
        std::string sig = std::to_string(cx / 8) + ":" + std::to_string(cy / 8) + ":" + label;
        if (!seenSignatures.insert(sig).second) continue;

        kept.push_back(n);
        if (static_cast<int>(kept.size()) >= maxNodes) break;
    }

    std::ostringstream out;
    for (size_t i = 0; i < kept.size(); ++i) {
        const RawA11yNode& n = kept[i];
        int cx = (n.left + n.right) / 2;
        int cy = (n.top + n.bottom) / 2;
        out << "@e" << (i + 1) << " " << n.className;
        if (!n.text.empty()) {
            out << " text=\"" << n.text << "\"";
        }
        if (!n.contentDesc.empty() && n.contentDesc != n.text) {
            out << " desc=\"" << n.contentDesc << "\"";
        }
        if (!n.viewId.empty()) {
            out << " id=" << n.viewId;
        }
        out << " (" << cx << "," << cy << ")";
        if (n.clickable) out << " [click]";
        if (n.editable) out << " [edit]";
        if (n.scrollable) out << " [scroll]";
        if (n.checkable) out << (n.checked ? " [checked]" : " [unchecked]");
        out << "\n";
    }
    return out.str();
}

std::vector<RankedResult> rankMemoriesBm25(
    const std::string& query,
    const std::vector<MemoryDoc>& docs,
    int64_t nowMs,
    int topK
) {
    std::vector<RankedResult> results;
    if (docs.empty() || topK <= 0) return results;

    std::vector<std::string> qTokens = tokenizeLower(query);
    if (qTokens.empty()) {
        for (const auto& d : docs) {
            results.push_back({d.id, d.weight});
        }
        std::sort(results.begin(), results.end(), [](const RankedResult& a, const RankedResult& b) {
            return a.score > b.score;
        });
        if (static_cast<int>(results.size()) > topK) results.resize(topK);
        return results;
    }

    const size_t N = docs.size();
    std::vector<std::unordered_map<std::string, int>> termFreqs(N);
    std::vector<int> docLens(N, 0);
    std::unordered_map<std::string, int> docFreq;

    double totalLen = 0.0;
    for (size_t i = 0; i < N; ++i) {
        auto tokens = tokenizeLower(docs[i].content);
        docLens[i] = static_cast<int>(tokens.size());
        totalLen += docLens[i];
        std::unordered_set<std::string> uniqueInDoc;
        for (const auto& t : tokens) {
            termFreqs[i][t]++;
            if (uniqueInDoc.insert(t).second) {
                docFreq[t]++;
            }
        }
    }
    double avgDl = (N > 0 && totalLen > 0.0) ? (totalLen / static_cast<double>(N)) : 1.0;

    const double k1 = 1.5;
    const double b = 0.75;
    const double msPerDay = 86400000.0;

    results.reserve(N);
    for (size_t i = 0; i < N; ++i) {
        double score = 0.0;
        for (const auto& qt : qTokens) {
            auto tfIt = termFreqs[i].find(qt);
            if (tfIt == termFreqs[i].end()) continue;
            int tf = tfIt->second;
            int df = docFreq[qt];
            double idf = std::log((static_cast<double>(N) - df + 0.5) / (df + 0.5) + 1.0);
            double denom = tf + k1 * (1.0 - b + b * (docLens[i] / avgDl));
            score += idf * ((tf * (k1 + 1.0)) / denom);
        }

        double ageDays = 0.0;
        if (nowMs > docs[i].timestampMs && docs[i].timestampMs > 0) {
            ageDays = static_cast<double>(nowMs - docs[i].timestampMs) / msPerDay;
        }
        double recencyBoost = 1.0 / (1.0 + 0.05 * ageDays);
        double finalScore = (score + 0.08 * recencyBoost) * static_cast<double>(docs[i].weight);
        if (score > 0.0 || finalScore > 0.05) {
            results.push_back({docs[i].id, static_cast<float>(finalScore)});
        }
    }

    std::sort(results.begin(), results.end(), [](const RankedResult& a, const RankedResult& b) {
        return a.score > b.score;
    });
    if (static_cast<int>(results.size()) > topK) {
        results.resize(topK);
    }
    return results;
}

int estimateTokensFast(const std::string& text) {
    if (text.empty()) return 0;
    int asciiChars = 0;
    int nonAsciiBytes = 0;
    for (unsigned char c : text) {
        if (c < 128) asciiChars++;
        else nonAsciiBytes++;
    }
    return (asciiChars + 3) / 4 + (nonAsciiBytes + 1) / 2;
}

int computeCompactionCutoff(
    const std::vector<int>& messageTokenCounts,
    const std::vector<int>& messageRoles,
    int maxContextTokens,
    int protectLastN
) {
    const int n = static_cast<int>(messageTokenCounts.size());
    if (n <= protectLastN + 1 || maxContextTokens <= 0) return 0;

    int total = 0;
    for (int t : messageTokenCounts) total += t;
    if (total * 2 < maxContextTokens) return 0;

    int target = static_cast<int>(maxContextTokens * 0.45);
    int cutoff = 0;
    int remaining = total;
    int maxCutoff = std::max(0, n - protectLastN);

    while (cutoff < maxCutoff && remaining > target) {
        remaining -= messageTokenCounts[cutoff];
        cutoff++;
    }

    while (cutoff > 0 && cutoff < n && messageRoles[cutoff] == 3) {
        cutoff--;
    }
    return cutoff;
}

float computeFrameDiffPercent(
    const uint8_t* prevRgba,
    const uint8_t* currRgba,
    int width,
    int height,
    int stridePixels
) {
    if (!prevRgba || !currRgba || width <= 0 || height <= 0) return 100.0f;
    if (stridePixels <= 0) stridePixels = 4;

    int sampled = 0;
    int changed = 0;
    for (int y = 0; y < height; y += stridePixels) {
        const int rowOffset = y * width * 4;
        for (int x = 0; x < width; x += stridePixels) {
            const int idx = rowOffset + x * 4;
            int dr = std::abs(static_cast<int>(prevRgba[idx]) - static_cast<int>(currRgba[idx]));
            int dg = std::abs(static_cast<int>(prevRgba[idx + 1]) - static_cast<int>(currRgba[idx + 1]));
            int db = std::abs(static_cast<int>(prevRgba[idx + 2]) - static_cast<int>(currRgba[idx + 2]));
            if (dr + dg + db > 28) {
                changed++;
            }
            sampled++;
        }
    }
    if (sampled == 0) return 0.0f;
    return (static_cast<float>(changed) * 100.0f) / static_cast<float>(sampled);
}

}
