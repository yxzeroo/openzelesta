cmake_minimum_required(VERSION 3.20)
project(zelesta_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")

if(NOT WIN32)
    message(FATAL_ERROR "zelesta-native is a Windows library")
endif()

find_package(JNI REQUIRED)

# Optional override (128 hex digits); see src/engine/health_key.h.
set(ZELESTA_HEALTH_KEY "" CACHE STRING "Optional Ed25519 secret key override for the health proof")

# Code the launcher's native library uses as well.
set(SHARED_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../native-shared)
file(GLOB_RECURSE ZELESTA_SOURCES CONFIGURE_DEPENDS src/*.cpp src/*.h
     ${SHARED_DIR}/*.cpp ${SHARED_DIR}/*.c ${SHARED_DIR}/*.h)
add_library(zelesta-native SHARED ${ZELESTA_SOURCES})
target_include_directories(zelesta-native PRIVATE ${SHARED_DIR} ${JNI_INCLUDE_DIRS})
target_compile_definitions(zelesta-native PRIVATE UNICODE _UNICODE NOMINMAX WIN32_LEAN_AND_MEAN
                           _WIN32_WINNT=0x0A00 "ZELESTA_HEALTH_KEY=\"${ZELESTA_HEALTH_KEY}\"")
target_link_libraries(zelesta-native PRIVATE bcrypt winhttp wintrust advapi32 shell32)
if(MSVC)
    target_compile_options(zelesta-native PRIVATE /W4 /utf-8 $<$<COMPILE_LANGUAGE:C>:/wd4244 /wd4146 /wd4132>)
endif()
