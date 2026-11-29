#include <jni.h>
#include <whisper.h>
#include <string>
#include <vector>
#include <cstdint>
extern "C" JNIEXPORT jlong JNICALL Java_mx_mexicotv_player_SmartSpeech_nativeOpen(JNIEnv* e,jclass,jstring path) {
 const char* p=e->GetStringUTFChars(path,nullptr); if(!p)return 0;
 auto params=whisper_context_default_params();params.use_gpu=false;
 auto* ctx=whisper_init_from_file_with_params(p,params);e->ReleaseStringUTFChars(path,p);
 return reinterpret_cast<jlong>(ctx);
}
extern "C" JNIEXPORT void JNICALL Java_mx_mexicotv_player_SmartSpeech_nativeClose(JNIEnv*,jclass,jlong handle) {
 if(handle)whisper_free(reinterpret_cast<whisper_context*>(handle));
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_mx_mexicotv_player_SmartSpeech_nativeRecognize(JNIEnv* e,jclass,jlong handle,jfloatArray samples,jint threads) {
 auto* ctx=reinterpret_cast<whisper_context*>(handle);if(!ctx||!samples)return nullptr;
 auto n=e->GetArrayLength(samples);if(n<16000||n>16000*12)return nullptr;
 std::vector<float> pcm(n);e->GetFloatArrayRegion(samples,0,n,pcm.data());
 auto p=whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
 p.n_threads=threads;p.translate=false;p.language="auto";p.detect_language=false;p.no_context=true;p.single_segment=true;p.no_timestamps=true;p.print_progress=false;p.print_realtime=false;p.print_timestamps=false;p.print_special=false;p.max_tokens=96;p.temperature_inc=0.0f;
 if(whisper_full(ctx,p,pcm.data(),n)!=0)return nullptr;
 const char* lang=whisper_lang_str(whisper_full_lang_id(ctx));std::string out=lang?lang:"";out+="\n";
 for(int i=0;i<whisper_full_n_segments(ctx);++i){const char* t=whisper_full_get_segment_text(ctx,i);if(t)out+=t;}
 auto bytes=e->NewByteArray(static_cast<jsize>(out.size()));if(bytes)e->SetByteArrayRegion(bytes,0,static_cast<jsize>(out.size()),reinterpret_cast<const jbyte*>(out.data()));return bytes;
}
