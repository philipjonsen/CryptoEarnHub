#include <jni.h>
#include <string>
#include <vector>
#include <cstring>
#include <cstdint>
#include <mutex>
#include <atomic>
#include "randomx.h"

namespace {
    std::mutex g_cache_mutex;
    randomx_cache* g_cache = nullptr;
    std::vector<uint8_t> g_seed_hash;
    randomx_flags g_flags = RANDOMX_FLAG_DEFAULT;

    bool hexToBytes(const char* hex, std::vector<uint8_t>& out) {
        size_t len = strlen(hex);
        if (len % 2 != 0) return false;
        out.resize(len / 2);
        for (size_t i = 0; i < out.size(); ++i) {
            unsigned int byteVal = 0;
            if (sscanf(hex + (i * 2), "%2x", &byteVal) != 1) return false;
            out[i] = static_cast<uint8_t>(byteVal);
        }
        return true;
    }

    std::string bytesToHex(const uint8_t* data, size_t len) {
        static const char* digits = "0123456789abcdef";
        std::string out;
        out.reserve(len * 2);
        for (size_t i = 0; i < len; ++i) {
            out.push_back(digits[(data[i] >> 4) & 0xF]);
            out.push_back(digits[data[i] & 0xF]);
        }
        return out;
    }

    uint64_t parseStratumTarget64(const std::vector<uint8_t>& targetBytes) {
        if (targetBytes.size() == 4) {
            uint32_t t32 = 0;
            std::memcpy(&t32, targetBytes.data(), 4); // little-endian
            return (static_cast<uint64_t>(t32) << 32) | 0xFFFFFFFFULL;
        } else if (targetBytes.size() >= 8) {
            uint64_t t64 = 0;
            std::memcpy(&t64, targetBytes.data(), 8);
            return t64;
        }
        return 0ULL;
    }
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_cryptoearnhub_app_mining_NativeRandomX_initSeed(
        JNIEnv* env, jobject, jstring seedHexJ) {
    const char* seedHex = env->GetStringUTFChars(seedHexJ, nullptr);
    std::vector<uint8_t> newSeed;
    bool ok = hexToBytes(seedHex, newSeed);
    env->ReleaseStringUTFChars(seedHexJ, seedHex);
    if (!ok || newSeed.size() != 32) return JNI_FALSE;

    std::lock_guard<std::mutex> lock(g_cache_mutex);
    if (g_cache != nullptr && g_seed_hash == newSeed) {
        return JNI_TRUE;
    }

    if (g_cache == nullptr) {
        g_flags = randomx_get_flags(); // Uses JIT + hardware AES when available
        g_cache = randomx_alloc_cache(g_flags);
        if (g_cache == nullptr) {
            g_flags = RANDOMX_FLAG_DEFAULT;
            g_cache = randomx_alloc_cache(g_flags);
        }
        if (g_cache == nullptr) return JNI_FALSE;
    }

    randomx_init_cache(g_cache, newSeed.data(), newSeed.size());
    g_seed_hash = std::move(newSeed);
    return JNI_TRUE;
}

JNIEXPORT jlong JNICALL
Java_com_cryptoearnhub_app_mining_NativeRandomX_createVm(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(g_cache_mutex);
    if (g_cache == nullptr) return 0L;
    randomx_vm* vm = randomx_create_vm(g_flags, g_cache, nullptr);
    return reinterpret_cast<jlong>(vm);
}

JNIEXPORT void JNICALL
Java_com_cryptoearnhub_app_mining_NativeRandomX_destroyVm(JNIEnv*, jobject, jlong vmPtr) {
    auto* vm = reinterpret_cast<randomx_vm*>(vmPtr);
    if (vm != nullptr) {
        randomx_destroy_vm(vm);
    }
}

/**
 * Scans [batchSize] nonces starting at [startNonce].
 * Returns "nonceHex:resultHex" if a valid share <= target is found, or null otherwise.
 */
JNIEXPORT jstring JNICALL
Java_com_cryptoearnhub_app_mining_NativeRandomX_mineBatch(
        JNIEnv* env, jobject,
        jlong vmPtr,
        jstring blobHexJ,
        jstring targetHexJ,
        jlong startNonce,
        jint batchSize) {
    auto* vm = reinterpret_cast<randomx_vm*>(vmPtr);
    if (vm == nullptr) return nullptr;

    const char* blobHex = env->GetStringUTFChars(blobHexJ, nullptr);
    const char* targetHex = env->GetStringUTFChars(targetHexJ, nullptr);

    std::vector<uint8_t> blob;
    std::vector<uint8_t> targetBytes;
    bool valid = hexToBytes(blobHex, blob) && hexToBytes(targetHex, targetBytes);

    env->ReleaseStringUTFChars(blobHexJ, blobHex);
    env->ReleaseStringUTFChars(targetHexJ, targetHex);

    // Monero hashing blob requires nonce at bytes [39..42]
    if (!valid || blob.size() < 43) return nullptr;

    uint64_t target64 = parseStratumTarget64(targetBytes);
    uint8_t hash[RANDOMX_HASH_SIZE];

    for (int i = 0; i < batchSize; ++i) {
        uint32_t nonce = static_cast<uint32_t>(startNonce + i);
        std::memcpy(blob.data() + 39, &nonce, sizeof(uint32_t));

        randomx_calculate_hash(vm, blob.data(), blob.size(), hash);

        uint64_t hashTop64 = 0;
        std::memcpy(&hashTop64, hash + 24, sizeof(uint64_t));

        if (hashTop64 <= target64) {
            std::string nonceHex = bytesToHex(blob.data() + 39, 4);
            std::string resultHex = bytesToHex(hash, RANDOMX_HASH_SIZE);
            std::string found = nonceHex + ":" + resultHex;
            return env->NewStringUTF(found.c_str());
        }
    }
    return nullptr;
}

JNIEXPORT void JNICALL
Java_com_cryptoearnhub_app_mining_NativeRandomX_releaseAll(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(g_cache_mutex);
    if (g_cache != nullptr) {
        randomx_release_cache(g_cache);
        g_cache = nullptr;
        g_seed_hash.clear();
    }
}

}
