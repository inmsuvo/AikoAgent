cmake_minimum_required(VERSION 3.22.1)
project("aiko_pty" C)

add_library(aiko_pty SHARED
    aiko_pty.c
)

target_compile_options(aiko_pty PRIVATE
    -Wall
    -Wextra
    -O2
)

# 16 KB page alignment for Android 15+ devices
target_link_options(aiko_pty PRIVATE
    "-Wl,-z,max-page-size=16384"
)

find_library(log-lib log)

target_link_libraries(aiko_pty
    ${log-lib}
)
