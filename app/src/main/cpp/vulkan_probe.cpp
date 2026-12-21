#include <jni.h>
#include <vulkan/vulkan.h>

#include <algorithm>
#include <cstdint>
#include <sstream>
#include <string>
#include <vector>

namespace {
std::string resultForVk(const char* operation, VkResult result) {
    std::ostringstream out;
    out << operation << " failed (VkResult " << static_cast<int>(result) << ")";
    return out.str();
}

const char* deviceTypeName(VkPhysicalDeviceType type) {
    switch (type) {
        case VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU: return "integrated GPU";
        case VK_PHYSICAL_DEVICE_TYPE_DISCRETE_GPU: return "discrete GPU";
        case VK_PHYSICAL_DEVICE_TYPE_VIRTUAL_GPU: return "virtual GPU";
        case VK_PHYSICAL_DEVICE_TYPE_CPU: return "CPU";
        default: return "other";
    }
}

std::string probe() {
    VkApplicationInfo appInfo{};
    appInfo.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    appInfo.pApplicationName = "UQBA Game Engine diagnostics";
    appInfo.applicationVersion = VK_MAKE_VERSION(0, 11, 0);
    appInfo.pEngineName = "UQBA";
    appInfo.engineVersion = VK_MAKE_VERSION(0, 11, 0);
    appInfo.apiVersion = VK_API_VERSION_1_0;

    VkInstanceCreateInfo createInfo{};
    createInfo.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    createInfo.pApplicationInfo = &appInfo;

    VkInstance instance = VK_NULL_HANDLE;
    VkResult status = vkCreateInstance(&createInfo, nullptr, &instance);
    if (status != VK_SUCCESS) {
        return std::string("Vulkan loader found, but instance creation failed: ") +
               resultForVk("vkCreateInstance", status);
    }

    std::ostringstream out;
    out << "Vulkan instance creation: PASSED\n";

    uint32_t deviceCount = 0;
    status = vkEnumeratePhysicalDevices(instance, &deviceCount, nullptr);
    if (status != VK_SUCCESS) {
        out << resultForVk("vkEnumeratePhysicalDevices(count)", status);
        vkDestroyInstance(instance, nullptr);
        return out.str();
    }
    out << "Physical devices: " << deviceCount << "\n";

    if (deviceCount == 0) {
        out << "No Vulkan physical device was exposed to this app process.\n";
        vkDestroyInstance(instance, nullptr);
        return out.str();
    }

    std::vector<VkPhysicalDevice> devices(deviceCount);
    status = vkEnumeratePhysicalDevices(instance, &deviceCount, devices.data());
    if (status != VK_SUCCESS) {
        out << resultForVk("vkEnumeratePhysicalDevices(list)", status);
        vkDestroyInstance(instance, nullptr);
        return out.str();
    }

    for (uint32_t i = 0; i < deviceCount; ++i) {
        VkPhysicalDeviceProperties properties{};
        vkGetPhysicalDeviceProperties(devices[i], &properties);

        out << "Device " << (i + 1) << ": " << properties.deviceName << "\n";
        out << "  Type: " << deviceTypeName(properties.deviceType) << "\n";
        out << "  Vulkan API: "
            << VK_API_VERSION_MAJOR(properties.apiVersion) << "."
            << VK_API_VERSION_MINOR(properties.apiVersion) << "."
            << VK_API_VERSION_PATCH(properties.apiVersion) << "\n";
        out << "  Driver version: " << properties.driverVersion << "\n";

        uint32_t extensionCount = 0;
        VkResult extStatus = vkEnumerateDeviceExtensionProperties(
            devices[i], nullptr, &extensionCount, nullptr);
        bool swapchain = false;
        if (extStatus == VK_SUCCESS && extensionCount > 0) {
            std::vector<VkExtensionProperties> extensions(extensionCount);
            extStatus = vkEnumerateDeviceExtensionProperties(
                devices[i], nullptr, &extensionCount, extensions.data());
            if (extStatus == VK_SUCCESS) {
                swapchain = std::any_of(
                    extensions.begin(), extensions.end(),
                    [](const VkExtensionProperties& extension) {
                        return std::string(extension.extensionName) == VK_KHR_SWAPCHAIN_EXTENSION_NAME;
                    });
            }
        }
        out << "  Device extensions: "
            << (extStatus == VK_SUCCESS ? std::to_string(extensionCount) : "query failed") << "\n";
        out << "  VK_KHR_swapchain: " << (swapchain ? "available" : "not advertised") << "\n";

        uint32_t queueCount = 0;
        vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &queueCount, nullptr);
        std::vector<VkQueueFamilyProperties> queues(queueCount);
        if (queueCount > 0) {
            vkGetPhysicalDeviceQueueFamilyProperties(devices[i], &queueCount, queues.data());
        }
        bool graphics = false;
        bool compute = false;
        uint32_t graphicsFamily = UINT32_MAX;
        for (uint32_t family = 0; family < queueCount; ++family) {
            const auto& queue = queues[family];
            if (queue.queueCount == 0) continue;
            if ((queue.queueFlags & VK_QUEUE_GRAPHICS_BIT) != 0) {
                graphics = true;
                if (graphicsFamily == UINT32_MAX) graphicsFamily = family;
            }
            compute = compute || (queue.queueFlags & VK_QUEUE_COMPUTE_BIT) != 0;
        }
        out << "  Graphics queue: " << (graphics ? "available" : "not found") << "\\n";
        out << "  Compute queue: " << (compute ? "available" : "not found") << "\\n";

        if (graphicsFamily != UINT32_MAX) {
            const float priority = 1.0f;
            VkDeviceQueueCreateInfo queueInfo{};
            queueInfo.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
            queueInfo.queueFamilyIndex = graphicsFamily;
            queueInfo.queueCount = 1;
            queueInfo.pQueuePriorities = &priority;

            VkDeviceCreateInfo deviceInfo{};
            deviceInfo.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
            deviceInfo.queueCreateInfoCount = 1;
            deviceInfo.pQueueCreateInfos = &queueInfo;

            VkDevice logicalDevice = VK_NULL_HANDLE;
            const VkResult deviceStatus = vkCreateDevice(
                devices[i], &deviceInfo, nullptr, &logicalDevice);
            if (deviceStatus == VK_SUCCESS) {
                VkQueue graphicsQueue = VK_NULL_HANDLE;
                vkGetDeviceQueue(logicalDevice, graphicsFamily, 0, &graphicsQueue);
                const VkResult idleStatus = vkDeviceWaitIdle(logicalDevice);
                out << "  Logical device creation: PASSED\\n";
                out << "  Graphics queue retrieval: "
                    << (graphicsQueue != VK_NULL_HANDLE ? "PASSED" : "FAILED") << "\\n";
                out << "  Device idle check: "
                    << (idleStatus == VK_SUCCESS ? "PASSED" : resultForVk("vkDeviceWaitIdle", idleStatus))
                    << "\\n";
                vkDestroyDevice(logicalDevice, nullptr);
            } else {
                out << "  Logical device creation: "
                    << resultForVk("vkCreateDevice", deviceStatus) << "\\n";
            }
        } else {
            out << "  Logical device creation: SKIPPED (no graphics queue)\\n";
        }
    }

    out << "Probe scope: instance, physical-device and logical-device/graphics-queue checks only; no Android surface, swapchain, rendered frame, shader or game test was run.\n";
    vkDestroyInstance(instance, nullptr);
    return out.str();
}
}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_uqbah_gameengine_VulkanDiagnostics_probe(JNIEnv* env, jobject /* thiz */) {
    const std::string report = probe();
    return env->NewStringUTF(report.c_str());
}
