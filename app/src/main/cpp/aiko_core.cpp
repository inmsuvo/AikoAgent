#include <jni.h>
#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <sstream>
#include <string>
#include <unordered_map>
#include <vector>

namespace aiko {

static std::vector<std::string> tokenize(const std::string& input) {
    std::vector<std::string> tokens;
    std::string cur;
    for (unsigned char ch : input) {
        if (std::isalnum(ch)) {
            cur.push_back(static_cast<char>(std::tolower(ch)));
        } else if (!cur.empty()) {
            if (cur.size() >= 2) tokens.push_back(cur);
            cur.clear();
        }
    }
    if (cur.size() >= 2) tokens.push_back(cur);
    return tokens;
}

// 1. Prune verbose Accessibility UI tree lines to keep only interactive / labeled nodes up to maxNodes.
static std::string pruneTreeImpl(const std::string& rawTree, int maxNodes) {
    if (maxNodes <= 0) return "";
    std::istringstream iss(rawTree);
    std::ostringstream oss;
    std::string line;
    int kept = 0;
    while (std::getline(iss, line) && kept < maxNodes) {
        if (line.empty()) continue;
        const bool useful =
            line.find("click=1") != std::string::npos ||
            line.find("edit=1") != std::string::npos ||
            line.find("text=") != std::string::npos ||
            line.find("desc=") != std::string::npos;
        if (!useful) continue;
        if (line.size() > 180) line.resize(180);
        oss << line << "\n";
        ++kept;
    }
    return oss.str();
}

// 2. Okapi BM25 ranking over companion memory entries.
static std::vector<int> rankBm25Impl(
    const std::string& query,
    const std::vector<std::string>& docs,
    int topK
) {
    const int n = static_cast<int>(docs.size());
    if (n == 0 || topK <= 0) return {};

    auto qTokens = tokenize(query);
    if (qTokens.empty()) {
        std::vector<int> fallback;
        int limit = std::min(n, topK);
        for (int i = 0; i < limit; ++i) fallback.push_back(i);
        return fallback;
    }

    std::vector<std::unordered_map<std::string, int>> tf(n);
    std::vector<int> docLen(n, 0);
    std::unordered_map<std::string, int> df;
    double avgLen = 0.0;

    for (int i = 0; i < n; ++i) {
        auto toks = tokenize(docs[i]);
        docLen[i] = static_cast<int>(toks.size());
        avgLen += docLen[i];
        std::unordered_map<std::string, bool> seen;
        for (const auto& t : toks) {
            tf[i][t]++;
            if (!seen[t]) {
                seen[t] = true;
                df[t]++;
            }
        }
    }
    avgLen = std::max(1.0, avgLen / static_cast<double>(n));

    constexpr double k1 = 1.5;
    constexpr double b = 0.75;
    std::vector<std::pair<double, int>> scored;
    scored.reserve(n);

    for (int i = 0; i < n; ++i) {
        double score = 0.0;
        for (const auto& qt : qTokens) {
            auto it = tf[i].find(qt);
            if (it == tf[i].end()) continue;
            int f = it->second;
            int d = df[qt];
            double idf = std::log((static_cast<double>(n) - d + 0.5) / (d + 0.5) + 1.0);
            double denom = f + k1 * (1.0 - b + b * (static_cast<double>(docLen[i]) / avgLen));
            score += idf * ((f * (k1 + 1.0)) / denom);
        }
        scored.push_back({score, i});
    }

    std::stable_sort(scored.begin(), scored.end(), [](const auto& a, const auto& b) {
        return a.first > b.first;
    });

    std::vector<int> result;
    int limit = std::min(n, topK);
    for (int i = 0; i < limit; ++i) {
        if (scored[i].first > 0.0 || result.empty()) {
            result.push_back(scored[i].second);
        }
    }
    return result;
}

// 3. Context compaction cutoff: returns first message index to keep within maxTokenBudget.
static int compactionCutoffImpl(const std::vector<int>& tokenCounts, int maxBudget) {
    if (tokenCounts.empty() || maxBudget <= 0) return 0;
    int sum = 0;
    int keepFrom = static_cast<int>(tokenCounts.size());
    for (int i = static_cast<int>(tokenCounts.size()) - 1; i >= 0; --i) {
        int cost = std::max(1, tokenCounts[i]);
        if (sum + cost > maxBudget && keepFrom < static_cast<int>(tokenCounts.size())) {
            break;
        }
        sum += cost;
        keepFrom = i;
    }
    return keepFrom;
}

// 4. Fast RGBA frame delta ratio [0.0 .. 1.0] for Virtual Display screen change detection.
static float frameDiffImpl(const uint8_t* a, const uint8_t* b, int byteCount) {
    if (!a || !b || byteCount < 4) return 0.0f;
    const int pixels = byteCount / 4;
    int changed = 0;
    for (int i = 0; i < pixels * 4; i += 4) {
        int dr = std::abs(static_cast<int>(a[i]) - static_cast<int>(b[i]));
        int dg = std::abs(static_cast<int>(a[i + 1]) - static_cast<int>(b[i + 1]));
        int db = std::abs(static_cast<int>(a[i + 2]) - static_cast<int>(b[i + 2]));
        if (dr + dg + db > 36) ++changed;
    }
    return static_cast<float>(changed) / static_cast<float>(std::max(1, pixels));
}

} // namespace aiko

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_suvo_aiko_core_AikoNativeCore_nativePruneAccessibilityTree(
    JNIEnv* env, jclass, jstring rawTree, jint maxNodes
) {
    if (!rawTree) return env->NewStringUTF("");
    const char* chars = env->GetStringUTFChars(rawTree, nullptr);
    std::string input(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(rawTree, chars);
    std::string out = aiko::pruneTreeImpl(input, static_cast<int>(maxNodes));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jintArray JNICALL
Java_com_suvo_aiko_core_AikoNativeCore_nativeRankMemoriesBm25(
    JNIEnv* env, jclass, jstring query, jobjectArray docs, jint topK
) {
    const char* qChars = query ? env->GetStringUTFChars(query, nullptr) : nullptr;
    std::string qStr(qChars ? qChars : "");
    if (qChars) env->ReleaseStringUTFChars(query, qChars);

    std::vector<std::string> docVec;
    if (docs) {
        jsize len = env->GetArrayLength(docs);
        docVec.reserve(static_cast<size_t>(len));
        for (jsize i = 0; i < len; ++i) {
            auto jDoc = static_cast<jstring>(env->GetObjectArrayElement(docs, i));
            if (jDoc) {
                const char* dChars = env->GetStringUTFChars(jDoc, nullptr);
                docVec.emplace_back(dChars ? dChars : "");
                if (dChars) env->ReleaseStringUTFChars(jDoc, dChars);
                env->DeleteLocalRef(jDoc);
            } else {
                docVec.emplace_back("");
            }
        }
    }

    auto ranked = aiko::rankBm25Impl(qStr, docVec, static_cast<int>(topK));
    jintArray out = env->NewIntArray(static_cast<jsize>(ranked.size()));
    if (out && !ranked.empty()) {
        std::vector<jint> buf(ranked.begin(), ranked.end());
        env->SetIntArrayRegion(out, 0, static_cast<jsize>(buf.size()), buf.data());
    }
    return out;
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_core_AikoNativeCore_nativeComputeCompactionCutoff(
    JNIEnv* env, jclass, jintArray tokenCounts, jint maxBudget
) {
    if (!tokenCounts) return 0;
    jsize len = env->GetArrayLength(tokenCounts);
    std::vector<int> counts(static_cast<size_t>(len));
    if (len > 0) {
        jint* elems = env->GetIntArrayElements(tokenCounts, nullptr);
        for (jsize i = 0; i < len; ++i) counts[static_cast<size_t>(i)] = static_cast<int>(elems[i]);
        env->ReleaseIntArrayElements(tokenCounts, elems, JNI_ABORT);
    }
    return static_cast<jint>(aiko::compactionCutoffImpl(counts, static_cast<int>(maxBudget)));
}

JNIEXPORT jfloat JNICALL
Java_com_suvo_aiko_core_AikoNativeCore_nativeComputeRgbaFrameDiff(
    JNIEnv* env, jclass, jbyteArray frameA, jbyteArray frameB
) {
    if (!frameA || !frameB) return 0.0f;
    jsize lenA = env->GetArrayLength(frameA);
    jsize lenB = env->GetArrayLength(frameB);
    jsize len = std::min(lenA, lenB);
    if (len < 4) return 0.0f;
    jbyte* a = env->GetByteArrayElements(frameA, nullptr);
    jbyte* b = env->GetByteArrayElements(frameB, nullptr);
    float diff = aiko::frameDiffImpl(
        reinterpret_cast<const uint8_t*>(a),
        reinterpret_cast<const uint8_t*>(b),
        static_cast<int>(len)
    );
    env->ReleaseByteArrayElements(frameA, a, JNI_ABORT);
    env->ReleaseByteArrayElements(frameB, b, JNI_ABORT);
    return static_cast<jfloat>(diff);
}

} // extern "C"
