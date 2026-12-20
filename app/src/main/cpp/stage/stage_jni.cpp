// JNI bridge for 3D simulation (StageNative.kt); handles are only used on the playback thread.
#include <jni.h>
#include <vector>

#include "engine.h"

using stage::Engine;

namespace {
struct NativeHandle {
    Engine engine;
    int channels;
    std::vector<float> scratch;

    NativeHandle(int sampleRate, int ch) : engine(sampleRate, ch), channels(ch) {}
};

NativeHandle* handleOf(jlong handle) { return reinterpret_cast<NativeHandle*>(handle); }
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_loadHrtf(JNIEnv* env, jobject, jbyteArray data) {
    jsize size = env->GetArrayLength(data);
    jbyte* bytes = env->GetByteArrayElements(data, nullptr);
    if (bytes == nullptr) return JNI_FALSE;
    bool ok = stage::loadHrtf(reinterpret_cast<const uint8_t*>(bytes), static_cast<size_t>(size));
    env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jlong JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_create(JNIEnv*, jobject, jint sampleRate, jint channels) {
    if (sampleRate <= 0 || channels < 2 || channels > 8) return 0;
    return reinterpret_cast<jlong>(new NativeHandle(sampleRate, channels));
}

JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_setParams(JNIEnv* env, jobject, jlong handle, jfloatArray params) {
    NativeHandle* h = handleOf(handle);
    if (h == nullptr) return;
    jsize count = env->GetArrayLength(params);
    if (count != stage::ParamCount) return;
    float values[stage::ParamCount];
    env->GetFloatArrayRegion(params, 0, count, values);
    h->engine.setParams(values, count);
}

JNIEXPORT jboolean JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_process(JNIEnv* env, jobject, jlong handle, jobject input, jint inputOffset,
                                                                 jobject output, jint frames) {
    NativeHandle* h = handleOf(handle);
    auto* in = static_cast<uint8_t*>(env->GetDirectBufferAddress(input));
    auto* out = static_cast<int16_t*>(env->GetDirectBufferAddress(output));
    if (h == nullptr || in == nullptr || out == nullptr || frames <= 0) return JNI_TRUE;
    return h->engine.process(reinterpret_cast<const int16_t*>(in + inputOffset), out, frames) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_processFloat(JNIEnv* env, jobject, jlong handle, jfloatArray samples, jint frames) {
    NativeHandle* h = handleOf(handle);
    if (h == nullptr || samples == nullptr || frames <= 0) return JNI_TRUE;
    const jsize needed = static_cast<jsize>(frames) * h->channels;
    if (env->GetArrayLength(samples) < needed) return JNI_TRUE;
    if (static_cast<int>(h->scratch.size()) < needed) {
        h->scratch.resize(static_cast<size_t>(needed));
    }
    env->GetFloatArrayRegion(samples, 0, needed, h->scratch.data());
    const bool idle = h->engine.processFloat(h->scratch.data(), h->scratch.data(), frames);
    env->SetFloatArrayRegion(samples, 0, frames * 2, h->scratch.data());
    return idle ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_levels(JNIEnv* env, jobject, jlong handle, jfloatArray out) {
    NativeHandle* h = handleOf(handle);
    if (h == nullptr || env->GetArrayLength(out) < stage::KindCount) return;
    float values[stage::KindCount];
    h->engine.levels(values);
    env->SetFloatArrayRegion(out, 0, stage::KindCount, values);
}

JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_clear(JNIEnv*, jobject, jlong handle) {
    if (NativeHandle* h = handleOf(handle)) h->engine.clear();
}

JNIEXPORT void JNICALL
Java_com_music_bitchord_playback_audio_stage_StageNative_destroy(JNIEnv*, jobject, jlong handle) {
    delete handleOf(handle);
}

}
