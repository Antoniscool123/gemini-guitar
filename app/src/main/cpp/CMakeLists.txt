cmake_minimum_required(VERSION 3.22.1)
project(guitar_llm LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(LLAMA_CPP_DIR "${CMAKE_CURRENT_SOURCE_DIR}/third_party/llama.cpp")

if(NOT EXISTS "${LLAMA_CPP_DIR}/CMakeLists.txt")
    message(FATAL_ERROR
        "llama.cpp blev ikke fundet i: ${LLAMA_CPP_DIR}\n"
        "Kør i repo-roden før build:\n"
        "  git clone --depth 1 https://github.com/ggml-org/llama.cpp.git app/src/main/cpp/third_party/llama.cpp\n"
        "(GitHub Actions henter og cacher automatisk llama.cpp.)"
    )
endif()

# Locate llama.h across newer (include/llama.h) and older (llama.h) layouts
if(EXISTS "${LLAMA_CPP_DIR}/include/llama.h")
    set(LLAMA_HEADER "${LLAMA_CPP_DIR}/include/llama.h")
elseif(EXISTS "${LLAMA_CPP_DIR}/llama.h")
    set(LLAMA_HEADER "${LLAMA_CPP_DIR}/llama.h")
else()
    message(FATAL_ERROR "Kunne ikke finde llama.h i ${LLAMA_CPP_DIR}")
endif()

file(READ "${LLAMA_HEADER}" LLAMA_H_CONTENT)

# Feature-detect modern vs older llama.cpp C API signatures safely at configure time
if(LLAMA_H_CONTENT MATCHES "llama_model_get_vocab")
    add_compile_definitions(GUITAR_HAVE_MODEL_GET_VOCAB=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_model_load_from_file")
    add_compile_definitions(GUITAR_HAVE_MODEL_LOAD_NEW=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_model_free")
    add_compile_definitions(GUITAR_HAVE_MODEL_FREE_NEW=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_init_from_model")
    add_compile_definitions(GUITAR_HAVE_INIT_FROM_MODEL=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_vocab_is_eog")
    add_compile_definitions(GUITAR_HAVE_VOCAB_IS_EOG=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_model_chat_template")
    add_compile_definitions(GUITAR_HAVE_MODEL_CHAT_TEMPLATE=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_memory_clear")
    add_compile_definitions(GUITAR_HAVE_MEMORY_CLEAR=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_chat_apply_template[ \t\r\n]*\\([ \t\r\n]*const[ \t\r\n]+struct[ \t\r\n]+llama_model[ \t\r\n]*\\*")
    add_compile_definitions(GUITAR_CHAT_TEMPLATE_TAKES_MODEL=1)
endif()
if(LLAMA_H_CONTENT MATCHES "llama_sampler_chain_init")
    add_compile_definitions(GUITAR_HAVE_SAMPLER_API=1)
endif()

# Enforce CPU-only, lightweight Android build flags
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(GGML_OPENCL OFF CACHE BOOL "" FORCE)
set(GGML_METAL OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)

add_subdirectory("${LLAMA_CPP_DIR}" "${CMAKE_BINARY_DIR}/llama_cpp_build" EXCLUDE_FROM_ALL)

add_library(guitar_llm SHARED llama_bridge.cpp)

target_include_directories(guitar_llm PRIVATE
    "${LLAMA_CPP_DIR}/include"
    "${LLAMA_CPP_DIR}/ggml/include"
    "${LLAMA_CPP_DIR}"
)

target_compile_options(guitar_llm PRIVATE
    -O3
    -fno-finite-math-only
    -Wall
    -Wextra
    -Wno-unused-parameter
)

find_library(LOG_LIB log REQUIRED)
find_library(ANDROID_LIB android REQUIRED)

target_link_libraries(guitar_llm PRIVATE
    llama
    ${LOG_LIB}
    ${ANDROID_LIB}
)

if(TARGET ggml)
    target_link_libraries(guitar_llm PRIVATE ggml)
endif()
