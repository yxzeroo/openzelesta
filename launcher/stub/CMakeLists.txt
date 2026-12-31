cmake_minimum_required(VERSION 3.20)
project(zelesta_launcher_stub LANGUAGES C CXX RC)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")

if(NOT WIN32)
    message(FATAL_ERROR "ZelestaLauncher.exe is a Windows program")
endif()

set(SHARED_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../native-shared)
file(GLOB STUB_SOURCES CONFIGURE_DEPENDS src/*.cpp src/*.h resources/*.rc)
# tools/make_launcher_exe.py appends the packed launcher to this program.
add_executable(ZelestaLauncher WIN32 ${STUB_SOURCES} ${SHARED_DIR}/shared/process_guard.cpp)
target_include_directories(ZelestaLauncher PRIVATE ${SHARED_DIR})
target_compile_definitions(ZelestaLauncher PRIVATE UNICODE _UNICODE NOMINMAX WIN32_LEAN_AND_MEAN _WIN32_WINNT=0x0A00)
target_link_libraries(ZelestaLauncher PRIVATE bcrypt ncrypt crypt32 winhttp advapi32 shell32 ole32 user32)
if(MSVC)
    target_compile_options(ZelestaLauncher PRIVATE /W4 /utf-8)
endif()
