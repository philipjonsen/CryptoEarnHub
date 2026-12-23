cmake_minimum_required(VERSION 3.22.1)
project(native_miner LANGUAGES C CXX)

# This target is only included in fullMiner builds via the Gradle variant configuration.

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)
FetchContent_Declare(
    randomx
    GIT_REPOSITORY https://github.com/tevador/RandomX.git
    GIT_TAG        v1.2.1
)
FetchContent_MakeAvailable(randomx)

add_library(native_miner SHARED native-miner.cpp)

target_include_directories(native_miner PRIVATE ${randomx_SOURCE_DIR}/src)
target_compile_options(native_miner PRIVATE -O3)

target_link_libraries(native_miner
    randomx
    log
)
