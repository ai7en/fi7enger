cmake_minimum_required(VERSION 3.22.1)
project(filenger_native C)

set(CMAKE_C_STANDARD 11)

add_library(filenger_chd SHARED chd_writer.c chd_jni.c)
find_library(z-lib z)
find_library(log-lib log)
target_link_libraries(filenger_chd ${z-lib} ${log-lib})
