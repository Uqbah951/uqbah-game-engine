cmake_minimum_required(VERSION 3.22.1)
project(uqba_vulkan_probe LANGUAGES CXX)

add_library(uqba_vulkan_probe SHARED vulkan_probe.cpp)
target_compile_features(uqba_vulkan_probe PRIVATE cxx_std_17)
target_compile_options(uqba_vulkan_probe PRIVATE -Wall -Wextra -Werror=return-type)

find_library(vulkan-lib vulkan)
find_library(log-lib log)

target_link_libraries(uqba_vulkan_probe PRIVATE ${vulkan-lib} ${log-lib})
