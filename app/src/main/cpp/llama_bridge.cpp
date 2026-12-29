#include <jni.h>
#include <android/log.h>
#include <sys/sysinfo.h>

#include <atomic>
#include <algorithm>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <mutex>
#include <sstream>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "GuitarLLM"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

std::mutex g_engine_mutex;
std::atomic<bool> g_cancel_requested{false};
std::atomic<bool> g_backend_initialized{false};

llama_model* g_model = nullptr;
llama_context* g_ctx = nullptr;
int32_t g_n_ctx = 2048;
int32_t g_n_threads = 4;
std::string g_model_path;
uint64_t g_model_file_bytes = 0;
double g_last_tokens_per_sec = 0.0;

std::string jstring_to_utf8(JNIEnv* env, jstring jstr) {
    if (!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return {};
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
}

bool has_valid_gguf_header(const std::string& path, uint64_t& out_size, std::string& out_error) {
    FILE* f = std::fopen(path.c_str(), "rb");
    if (!f) {
        out_error = "Kunne ikke åbne model-filen.";
        return false;
    }
    uint8_t magic[4] = {0, 0, 0, 0};
    const size_t read_bytes = std::fread(magic, 1, 4, f);
    if (std::fseek(f, 0, SEEK_END) != 0) {
        std::fclose(f);
        out_error = "Kunne ikke læse filstørrelsen på modellen.";
        return false;
    }
    const long pos = std::ftell(f);
    std::fclose(f);

    if (read_bytes != 4 || pos <= 64) {
        out_error = "Filen er for lille eller ufuldstændig til at være en gyldig GGUF-model.";
        return false;
    }
    const uint32_t magic_le =
        static_cast<uint32_t>(magic[0]) |
        (static_cast<uint32_t>(magic[1]) << 8u) |
        (static_cast<uint32_t>(magic[2]) << 16u) |
        (static_cast<uint32_t>(magic[3]) << 24u);
    if (magic_le != 0x46554747u) {
        out_error = "Ugyldig GGUF-header. Kontrollér at filen er en rigtig .gguf-model.";
        return false;
    }
    out_size = static_cast<uint64_t>(pos);
    return true;
}

uint64_t get_available_ram_bytes() {
    struct sysinfo info {};
    if (sysinfo(&info) != 0) {
        return 0;
    }
    const uint64_t unit = static_cast<uint64_t>(info.mem_unit > 0 ? info.mem_unit : 1);
    return (static_cast<uint64_t>(info.freeram) + static_cast<uint64_t>(info.bufferram)) * unit;
}

void unload_locked() {
    if (g_ctx != nullptr) {
        llama_free(g_ctx);
        g_ctx = nullptr;
    }
    if (g_model != nullptr) {
#if defined(GUITAR_HAVE_MODEL_FREE_NEW)
        llama_model_free(g_model);
#else
        llama_free_model(g_model);
#endif
        g_model = nullptr;
    }
    g_model_path.clear();
    g_model_file_bytes = 0;
}

void clear_kv_cache(llama_context* ctx) {
    if (!ctx) return;
#if defined(GUITAR_HAVE_MEMORY_CLEAR)
    llama_memory_clear(llama_get_memory(ctx), true);
#else
    llama_kv_cache_clear(ctx);
#endif
}

const auto* get_vocab_or_model(llama_model* model) {
#if defined(GUITAR_HAVE_MODEL_GET_VOCAB)
    return llama_model_get_vocab(model);
#else
    return model;
#endif
}

bool is_end_of_generation(llama_model* model, llama_token token) {
#if defined(GUITAR_HAVE_VOCAB_IS_EOG)
    return llama_vocab_is_eog(llama_model_get_vocab(model), token);
#else
    return llama_token_is_eog(model, token);
#endif
}

std::string token_to_piece_str(llama_model* model, llama_token token) {
    char buf[256];
    const auto* v = get_vocab_or_model(model);
    int32_t n = llama_token_to_piece(v, token, buf, sizeof(buf), 0, false);
    if (n < 0) {
        std::vector<char> big(static_cast<size_t>(-n) + 8, 0);
        n = llama_token_to_piece(v, token, big.data(), static_cast<int32_t>(big.size()), 0, false);
        if (n <= 0) return {};
        return std::string(big.data(), static_cast<size_t>(n));
    }
    return std::string(buf, static_cast<size_t>(n));
}

std::string format_chat_prompt(
    llama_model* model,
    const std::string& system_prompt,
    const std::string& user_prompt
) {
    std::vector<llama_chat_message> msgs;
    if (!system_prompt.empty()) {
        msgs.push_back({"system", system_prompt.c_str()});
    }
    msgs.push_back({"user", user_prompt.c_str()});

    const char* tmpl = nullptr;
#if defined(GUITAR_HAVE_MODEL_CHAT_TEMPLATE)
    tmpl = llama_model_chat_template(model, nullptr);
#endif

    std::vector<char> buf(system_prompt.size() + user_prompt.size() + 2048, 0);
    int32_t len = 0;
#if defined(GUITAR_CHAT_TEMPLATE_TAKES_MODEL)
    len = llama_chat_apply_template(model, tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
#else
    len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
#endif
    if (len > static_cast<int32_t>(buf.size())) {
        buf.resize(static_cast<size_t>(len) + 32, 0);
#if defined(GUITAR_CHAT_TEMPLATE_TAKES_MODEL)
        len = llama_chat_apply_template(model, tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
#else
        len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
#endif
    }

    if (len > 0) {
        return std::string(buf.data(), static_cast<size_t>(len));
    }

    // Fallback ChatML formatting if model metadata omits a chat template
    std::ostringstream ss;
    if (!system_prompt.empty()) {
        ss << "<|im_start|>system\n" << system_prompt << "<|im_end|>\n";
    }
    ss << "<|im_start|>user\n" << user_prompt << "<|im_end|>\n<|im_start|>assistant\n";
    return ss.str();
}

void emit_bytes(JNIEnv* env, jobject callback, jmethodID method, const std::string& bytes) {
    if (!callback || !method || bytes.empty()) return;
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(bytes.size()));
    if (!arr) return;
    env->SetByteArrayRegion(arr, 0, static_cast<jsize>(bytes.size()), reinterpret_cast<const jbyte*>(bytes.data()));
    env->CallVoidMethod(callback, method, arr);
    env->DeleteLocalRef(arr);
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeLoadModel(
    JNIEnv* env,
    jobject /* thiz */,
    jstring j_path,
    jint n_ctx,
    jint n_threads,
    jlong available_ram_hint_bytes
) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    g_cancel_requested.store(false);

    const std::string path = jstring_to_utf8(env, j_path);
    if (path.empty()) {
        return env->NewStringUTF("Modelstien er tom.");
    }

    uint64_t file_bytes = 0;
    std::string header_err;
    if (!has_valid_gguf_header(path, file_bytes, header_err)) {
        return env->NewStringUTF(header_err.c_str());
    }

    // Estimate memory needed (~1.25x file size + 220 MB KV/runtime overhead)
    const uint64_t required_bytes = static_cast<uint64_t>(file_bytes * 1.25) + (220ULL * 1024ULL * 1024ULL);
    const uint64_t avail_sys = get_available_ram_bytes();
    const uint64_t avail_hint = available_ram_hint_bytes > 0 ? static_cast<uint64_t>(available_ram_hint_bytes) : 0;
    const uint64_t best_avail = std::max(avail_sys, avail_hint);
    if (best_avail > 0 && best_avail < required_bytes) {
        std::ostringstream msg;
        msg << "For lidt ledig RAM til denne model. Kræver ca. "
            << (required_bytes / (1024 * 1024))
            << " MB, men telefonen har ca. "
            << (best_avail / (1024 * 1024))
            << " MB ledigt.";
        return env->NewStringUTF(msg.str().c_str());
    }

    unload_locked();

    if (!g_backend_initialized.exchange(true)) {
        llama_backend_init();
    }

    const int32_t safe_ctx = std::clamp<int32_t>(static_cast<int32_t>(n_ctx), 512, 4096);
    const int32_t safe_threads = std::clamp<int32_t>(static_cast<int32_t>(n_threads), 1, 8);

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    //mparams.use_mmap = true;

#if defined(GUITAR_HAVE_MODEL_LOAD_NEW)
    llama_model* model = llama_model_load_from_file(path.c_str(), mparams);
#else
    llama_model* model = llama_load_model_from_file(path.c_str(), mparams);
#endif
    if (!model) {
        return env->NewStringUTF("Kunne ikke indlæse GGUF-modellen. Kontrollér at filen understøttes og ikke er beskadiget.");
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = static_cast<uint32_t>(safe_ctx);
    cparams.n_batch = static_cast<uint32_t>(std::min<int32_t>(safe_ctx, 512));
    cparams.n_threads = safe_threads;
    cparams.n_threads_batch = safe_threads;

#if defined(GUITAR_HAVE_INIT_FROM_MODEL)
    llama_context* ctx = llama_init_from_model(model, cparams);
#else
    llama_context* ctx = llama_new_context_with_model(model, cparams);
#endif
    if (!ctx) {
#if defined(GUITAR_HAVE_MODEL_FREE_NEW)
        llama_model_free(model);
#else
        llama_free_model(model);
#endif
        return env->NewStringUTF("Kunne ikke oprette inference-kontekst (prøv lavere kontekstlængde).");
    }

    g_model = model;
    g_ctx = ctx;
    g_n_ctx = safe_ctx;
    g_n_threads = safe_threads;
    g_model_path = path;
    g_model_file_bytes = file_bytes;

    LOGI("Loaded model %s (%llu bytes, ctx=%d, threads=%d)",
         path.c_str(),
         static_cast<unsigned long long>(file_bytes),
         safe_ctx,
         safe_threads);
    return env->NewStringUTF("");
}

JNIEXPORT jstring JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeStreamGenerate(
    JNIEnv* env,
    jobject /* thiz */,
    jstring j_system_prompt,
    jstring j_user_prompt,
    jint max_tokens,
    jfloat temperature,
    jobject callback
) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (!g_model || !g_ctx) {
        return env->NewStringUTF("Ingen lokal AI-model er indlæst.");
    }

    jclass cb_cls = callback ? env->GetObjectClass(callback) : nullptr;
    jmethodID cb_method = cb_cls ? env->GetMethodID(cb_cls, "onTokenBytes", "([B)V") : nullptr;
    if (cb_cls) {
        env->DeleteLocalRef(cb_cls);
    }

    g_cancel_requested.store(false);
    clear_kv_cache(g_ctx);

    const std::string sys_prompt = jstring_to_utf8(env, j_system_prompt);
    const std::string user_prompt = jstring_to_utf8(env, j_user_prompt);
    const std::string formatted = format_chat_prompt(g_model, sys_prompt, user_prompt);

    const auto* vocab = get_vocab_or_model(g_model);
    const int32_t max_prompt_tokens = std::max<int32_t>(128, g_n_ctx - 64);
    std::vector<llama_token> prompt_tokens(static_cast<size_t>(formatted.size()) + 16);
    int32_t n_prompt = llama_tokenize(
        vocab,
        formatted.c_str(),
        static_cast<int32_t>(formatted.size()),
        prompt_tokens.data(),
        static_cast<int32_t>(prompt_tokens.size()),
        true,
        true
    );
    if (n_prompt < 0) {
        prompt_tokens.resize(static_cast<size_t>(-n_prompt) + 8);
        n_prompt = llama_tokenize(
            vocab,
            formatted.c_str(),
            static_cast<int32_t>(formatted.size()),
            prompt_tokens.data(),
            static_cast<int32_t>(prompt_tokens.size()),
            true,
            true
        );
    }
    if (n_prompt <= 0) {
        return env->NewStringUTF("Kunne ikke tokenizere prompten.");
    }
    if (n_prompt > max_prompt_tokens) {
        prompt_tokens.erase(prompt_tokens.begin(), prompt_tokens.begin() + (n_prompt - max_prompt_tokens));
        n_prompt = max_prompt_tokens;
    } else {
        prompt_tokens.resize(static_cast<size_t>(n_prompt));
    }

    // Evaluate prompt in safe chunks respecting n_batch
    const int32_t chunk_size = std::min<int32_t>(g_n_ctx, 512);
    for (int32_t offset = 0; offset < n_prompt; offset += chunk_size) {
        if (g_cancel_requested.load()) {
            return env->NewStringUTF("");
        }
        const int32_t n_eval = std::min<int32_t>(chunk_size, n_prompt - offset);
        llama_batch batch = llama_batch_get_one(prompt_tokens.data() + offset, n_eval);
        if (llama_decode(g_ctx, batch) != 0) {
            return env->NewStringUTF("Fejl under behandling af prompt i llama.cpp.");
        }
    }

    const int32_t safe_max_tokens = std::clamp<int32_t>(static_cast<int32_t>(max_tokens), 16, 1024);
    const float safe_temp = std::clamp<float>(static_cast<float>(temperature), 0.0f, 1.5f);

#if defined(GUITAR_HAVE_SAMPLER_API)
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);
    if (safe_temp <= 0.05f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.90f, 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(safe_temp));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(42));
    }
#endif

    const auto start_tp = std::chrono::steady_clock::now();
    int32_t generated = 0;
    llama_token cur_token = 0;

    for (int32_t i = 0; i < safe_max_tokens; ++i) {
        if (g_cancel_requested.load()) {
            break;
        }
        if (n_prompt + generated >= g_n_ctx - 1) {
            break;
        }

#if defined(GUITAR_HAVE_SAMPLER_API)
        cur_token = llama_sampler_sample(smpl, g_ctx, -1);
#else
        const float* logits = llama_get_logits_ith(g_ctx, -1);
        const int32_t n_vocab = llama_n_vocab(g_model);
        int32_t best = 0;
        float best_val = logits[0];
        for (int32_t v = 1; v < n_vocab; ++v) {
            if (logits[v] > best_val) {
                best_val = logits[v];
                best = v;
            }
        }
        cur_token = best;
#endif

        if (is_end_of_generation(g_model, cur_token)) {
            break;
        }

        const std::string piece = token_to_piece_str(g_model, cur_token);
        if (!piece.empty()) {
            emit_bytes(env, callback, cb_method, piece);
        }

        llama_batch next_batch = llama_batch_get_one(&cur_token, 1);
        if (llama_decode(g_ctx, next_batch) != 0) {
            LOGE("llama_decode failed at token %d", generated);
            break;
        }
        ++generated;
    }

#if defined(GUITAR_HAVE_SAMPLER_API)
    llama_sampler_free(smpl);
#endif

    const auto end_tp = std::chrono::steady_clock::now();
    const double secs = std::chrono::duration<double>(end_tp - start_tp).count();
    g_last_tokens_per_sec = secs > 0.01 ? static_cast<double>(generated) / secs : 0.0;

    return env->NewStringUTF("");
}

JNIEXPORT void JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeCancel(JNIEnv* /* env */, jobject /* thiz */) {
    g_cancel_requested.store(true);
}

JNIEXPORT void JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeUnload(JNIEnv* /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    g_cancel_requested.store(true);
    unload_locked();
}

JNIEXPORT jboolean JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeIsLoaded(JNIEnv* /* env */, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    return (g_model != nullptr && g_ctx != nullptr) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_aiguitarcoach_ai_NativeLlamaBridge_nativeGetRuntimeInfo(JNIEnv* env, jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    const double ram_gb = static_cast<double>(g_model_file_bytes) / (1024.0 * 1024.0 * 1024.0);
    std::ostringstream ss;
    ss << "{";
    ss << "\"loaded\":" << ((g_model != nullptr && g_ctx != nullptr) ? "true" : "false") << ",";
    ss << "\"ctx\":" << g_n_ctx << ",";
    ss << "\"threads\":" << g_n_threads << ",";
    ss << "\"modelGb\":" << ram_gb << ",";
    ss << "\"tokensPerSec\":" << g_last_tokens_per_sec;
    ss << "}";
    return env->NewStringUTF(ss.str().c_str());
}

} // extern "C"
