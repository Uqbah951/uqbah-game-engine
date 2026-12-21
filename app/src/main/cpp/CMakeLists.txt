cmake_minimum_required(VERSION 3.22.1)
project(uqba_game_engine LANGUAGES C CXX)

add_library(uqba_vulkan_probe SHARED vulkan_probe.cpp)
target_compile_features(uqba_vulkan_probe PRIVATE cxx_std_17)
target_compile_options(uqba_vulkan_probe PRIVATE -Wall -Wextra -Werror=return-type)

find_library(vulkan-lib vulkan)
find_library(log-lib log)
target_link_libraries(uqba_vulkan_probe PRIVATE ${vulkan-lib} ${log-lib})

if(NOT DEFINED UQBA_WINLATOR_CPP_DIR OR NOT EXISTS "${UQBA_WINLATOR_CPP_DIR}/CMakeLists.txt")
    message(FATAL_ERROR "Pinned Winlator Android engine source is missing. Run the Gradle fetchWinlatorEngine task first.")
endif()

add_subdirectory("${UQBA_WINLATOR_CPP_DIR}" "${CMAKE_BINARY_DIR}/winlator-engine")

# CMake de-duplicates repeated -include flags; use one compatibility header.
foreach(target_name winlator gladiorenderer)
    if(TARGET ${target_name})
        target_compile_options(${target_name} PRIVATE "SHELL:-include ${CMAKE_CURRENT_LIST_DIR}/winlator_compat.h")
    endif()
endforeach()
