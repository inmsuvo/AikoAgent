cmake_minimum_required(VERSION 3.22.1)
project("aiko_core")

add_library(
    aiko_core
    SHARED
    aiko_core.cpp
)

find_library(log-lib log)

target_link_libraries(
    aiko_core
    ${log-lib}
)
