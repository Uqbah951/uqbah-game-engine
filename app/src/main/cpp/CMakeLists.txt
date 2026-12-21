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

# Import upstream native X-server/rendering bridges while keeping UQBA's app identity.
add_subdirectory("${UQBA_WINLATOR_CPP_DIR}" "${CMAKE_BINARY_DIR}/winlator-engine")

# The pinned upstream time helper uses POSIX clock APIs without including time.h.
if(TARGET winlator)
    target_compile_options(winlator PRIVATE -include time.h -include string.h -include stdlib.h)
endif()
