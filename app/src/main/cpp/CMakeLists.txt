cmake_minimum_required(VERSION 3.22.1)
project("aiko_native")

add_library(
    aiko_native
    SHARED
    aiko_core.cpp
    aiko_jni.cpp
)

find_library(log-lib log)

target_include_directories(aiko_native PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(aiko_native ${log-lib})
