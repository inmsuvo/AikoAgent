#ifndef AIKO_CORE_H
#define AIKO_CORE_H

#include <cstdint>
#include <string>
#include <vector>

namespace aiko {

struct RawA11yNode {
    std::string className;
    std::string text;
    std::string contentDesc;
    std::string viewId;
    int left = 0;
    int top = 0;
    int right = 0;
    int bottom = 0;
    bool clickable = false;
    bool editable = false;
    bool scrollable = false;
    bool checkable = false;
    bool checked = false;
    bool visible = true;
};

struct MemoryDoc {
    std::string id;
    std::string tier;
    std::string content;
    int64_t timestampMs = 0;
    float weight = 1.0f;
};

struct RankedResult {
    std::string id;
    float score;
};

std::string pruneAndFormatA11yTree(
    const std::string& rawSerializedNodes,
    int screenWidth,
    int screenHeight,
    int maxNodes
);

std::vector<RankedResult> rankMemoriesBm25(
    const std::string& query,
    const std::vector<MemoryDoc>& docs,
    int64_t nowMs,
    int topK
);

int estimateTokensFast(const std::string& text);

int computeCompactionCutoff(
    const std::vector<int>& messageTokenCounts,
    const std::vector<int>& messageRoles,
    int maxContextTokens,
    int protectLastN
);

float computeFrameDiffPercent(
    const uint8_t* prevRgba,
    const uint8_t* currRgba,
    int width,
    int height,
    int stridePixels
);

}

#endif
