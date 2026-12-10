cmake_minimum_required(VERSION 3.22.1)
project(filenger_native C)

set(CMAKE_C_STANDARD 11)

# libchdr (чтение CHD: zlib, LZMA, FLAC, zstd) подключаем статически.
set(CHDR_WANT_TESTS OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(WITH_SYSTEM_ZLIB ON CACHE BOOL "" FORCE)
add_subdirectory(libchdr EXCLUDE_FROM_ALL)

add_library(filenger_chd SHARED chd_writer.c chd_reader.c chd_jni.c)
find_library(z-lib z)
find_library(log-lib log)
target_link_libraries(filenger_chd chdr-static ${z-lib} ${log-lib})
