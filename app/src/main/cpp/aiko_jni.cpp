#include <jni.h>
#include <string>
#include <vector>
#include "aiko_core.h"

static std::string jstringToStd(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string result(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return result;
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_suvo_aiko_nativebridge_AikoNativeEngine_nativePruneA11yTree(
    JNIEnv* env,
    jclass,
    jstring rawNodes,
    jint screenWidth,
    jint screenHeight,
    jint maxNodes
) {
    std::string input = jstringToStd(env, rawNodes);
    std::string out = aiko::pruneAndFormatA11yTree(input, screenWidth, screenHeight, maxNodes);
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jobjectArray JNICALL
Java_com_suvo_aiko_nativebridge_AikoNativeEngine_nativeRankMemories(
    JNIEnv* env,
    jclass,
    jstring query,
    jobjectArray ids,
    jobjectArray tiers,
    jobjectArray contents,
    jlongArray timestamps,
    jfloatArray weights,
    jlong nowMs,
    jint topK
) {
    std::string q = jstringToStd(env, query);
    jsize count = env->GetArrayLength(ids);
    std::vector<aiko::MemoryDoc> docs;
    docs.reserve(count);

    jlong* tsPtr = env->GetLongArrayElements(timestamps, nullptr);
    jfloat* wPtr = env->GetFloatArrayElements(weights, nullptr);

    for (jsize i = 0; i < count; ++i) {
        auto jId = static_cast<jstring>(env->GetObjectArrayElement(ids, i));
        auto jTier = static_cast<jstring>(env->GetObjectArrayElement(tiers, i));
        auto jContent = static_cast<jstring>(env->GetObjectArrayElement(contents, i));

        aiko::MemoryDoc doc;
        doc.id = jstringToStd(env, jId);
        doc.tier = jstringToStd(env, jTier);
        doc.content = jstringToStd(env, jContent);
        doc.timestampMs = tsPtr ? tsPtr[i] : 0;
        doc.weight = wPtr ? wPtr[i] : 1.0f;
        docs.push_back(doc);

        if (jId) env->DeleteLocalRef(jId);
        if (jTier) env->DeleteLocalRef(jTier);
        if (jContent) env->DeleteLocalRef(jContent);
    }

    if (tsPtr) env->ReleaseLongArrayElements(timestamps, tsPtr, JNI_ABORT);
    if (wPtr) env->ReleaseFloatArrayElements(weights, wPtr, JNI_ABORT);

    auto ranked = aiko::rankMemoriesBm25(q, docs, nowMs, topK);
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(ranked.size()), stringClass, nullptr);
    for (size_t i = 0; i < ranked.size(); ++i) {
        jstring idStr = env->NewStringUTF(ranked[i].id.c_str());
        env->SetObjectArrayElement(result, static_cast<jsize>(i), idStr);
        env->DeleteLocalRef(idStr);
    }
    return result;
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_nativebridge_AikoNativeEngine_nativeEstimateTokens(
    JNIEnv* env,
    jclass,
    jstring text
) {
    return aiko::estimateTokensFast(jstringToStd(env, text));
}

JNIEXPORT jint JNICALL
Java_com_suvo_aiko_nativebridge_AikoNativeEngine_nativeComputeCompactionCutoff(
    JNIEnv* env,
    jclass,
    jintArray tokenCounts,
    jintArray roleCodes,
    jint maxContextTokens,
    jint protectLastN
) {
    jsize n = env->GetArrayLength(tokenCounts);
    jint* tc = env->GetIntArrayElements(tokenCounts, nullptr);
    jint* rc = env->GetIntArrayElements(roleCodes, nullptr);

    std::vector<int> vTokens(tc, tc + n);
    std::vector<int> vRoles(rc, rc + n);

    env->ReleaseIntArrayElements(tokenCounts, tc, JNI_ABORT);
    env->ReleaseIntArrayElements(roleCodes, rc, JNI_ABORT);

    return aiko::computeCompactionCutoff(vTokens, vRoles, maxContextTokens, protectLastN);
}

JNIEXPORT jfloat JNICALL
Java_com_suvo_aiko_nativebridge_AikoNativeEngine_nativeComputeFrameDiff(
    JNIEnv* env,
    jclass,
    jbyteArray prevFrame,
    jbyteArray currFrame,
    jint width,
    jint height,
    jint stridePixels
) {
    jbyte* prev = env->GetByteArrayElements(prevFrame, nullptr);
    jbyte* curr = env->GetByteArrayElements(currFrame, nullptr);

    float diff = aiko::computeFrameDiffPercent(
        reinterpret_cast<const uint8_t*>(prev),
        reinterpret_cast<const uint8_t*>(curr),
        width,
        height,
        stridePixels
    );

    env->ReleaseByteArrayElements(prevFrame, prev, JNI_ABORT);
    env->ReleaseByteArrayElements(currFrame, curr, JNI_ABORT);
    return diff;
}

}
