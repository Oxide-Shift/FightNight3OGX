/* Vulkan entry points for the Android renderer, routed through whichever driver Fight Setup chose.
 *
 * The game module is linked on the device with -lvulkan. This file defines every Vulkan command the renderer
 * calls, so the linker binds those calls here instead, and each one jumps through a pointer taken from either
 * Android's own libvulkan.so or a copy that libadrenotools (BSD-2-Clause) points at the player's driver file.
 * Nothing in the renderer has to know which one is in use. Vulkan headers are used for types only. */
#if defined(__ANDROID__) && defined(__aarch64__)
#define VK_NO_PROTOTYPES
#include <vulkan/vulkan.h>
#include <dlfcn.h>
#include <limits.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "fight_driver.h"

/* Every vk* symbol the runtime archive leaves undefined (tests/driver_entry_points.py keeps this complete). */
#define FIGHT_VULKAN_COMMANDS(X) \
    X(vkAllocateCommandBuffers) X(vkAllocateDescriptorSets) X(vkAllocateMemory) X(vkBeginCommandBuffer) \
    X(vkBindBufferMemory) X(vkBindImageMemory) X(vkCmdBeginRenderPass) X(vkCmdBindDescriptorSets) \
    X(vkCmdBindIndexBuffer) X(vkCmdBindPipeline) X(vkCmdBindVertexBuffers) X(vkCmdBlitImage) \
    X(vkCmdClearAttachments) X(vkCmdCopyBufferToImage) X(vkCmdCopyImage) X(vkCmdCopyImageToBuffer) \
    X(vkCmdDraw) X(vkCmdDrawIndexed) X(vkCmdEndRenderPass) X(vkCmdPipelineBarrier) X(vkCmdPushConstants) \
    X(vkCmdResetQueryPool) X(vkCmdResolveImage) X(vkCmdSetBlendConstants) X(vkCmdSetScissor) \
    X(vkCmdSetStencilCompareMask) X(vkCmdSetStencilReference) X(vkCmdSetStencilWriteMask) X(vkCmdSetViewport) \
    X(vkCmdWriteTimestamp) X(vkCreateBuffer) X(vkCreateCommandPool) X(vkCreateDescriptorPool) \
    X(vkCreateDescriptorSetLayout) X(vkCreateDevice) X(vkCreateFence) X(vkCreateFramebuffer) \
    X(vkCreateGraphicsPipelines) X(vkCreateImage) X(vkCreateImageView) X(vkCreateInstance) \
    X(vkCreatePipelineCache) X(vkCreatePipelineLayout) X(vkCreateQueryPool) X(vkCreateRenderPass) \
    X(vkCreateSampler) X(vkCreateShaderModule) X(vkDestroyBuffer) X(vkDestroyCommandPool) \
    X(vkDestroyDescriptorPool) X(vkDestroyDescriptorSetLayout) X(vkDestroyDevice) X(vkDestroyFence) \
    X(vkDestroyFramebuffer) X(vkDestroyImage) X(vkDestroyImageView) X(vkDestroyInstance) X(vkDestroyPipeline) \
    X(vkDestroyPipelineCache) X(vkDestroyPipelineLayout) X(vkDestroySampler) X(vkDestroyShaderModule) \
    X(vkDeviceWaitIdle) X(vkEndCommandBuffer) X(vkEnumerateDeviceExtensionProperties) \
    X(vkEnumeratePhysicalDevices) X(vkFreeMemory) X(vkGetBufferMemoryRequirements) X(vkGetDeviceProcAddr) \
    X(vkGetDeviceQueue) X(vkGetFenceStatus) X(vkGetImageMemoryRequirements) X(vkGetPhysicalDeviceFeatures) \
    X(vkGetPhysicalDeviceFeatures2) X(vkGetPhysicalDeviceFormatProperties) \
    X(vkGetPhysicalDeviceMemoryProperties) X(vkGetPhysicalDeviceProperties) X(vkGetPhysicalDeviceProperties2) \
    X(vkGetPhysicalDeviceQueueFamilyProperties) X(vkGetPipelineCacheData) X(vkGetQueryPoolResults) \
    X(vkInvalidateMappedMemoryRanges) X(vkMapMemory) X(vkQueueSubmit) X(vkResetCommandBuffer) \
    X(vkResetDescriptorPool) X(vkResetFences) X(vkUpdateDescriptorSets) X(vkWaitForFences)

/* A tail jump through x16 (the ABI's linker scratch register) keeps every argument and return value as it was,
 * so no command needs its signature repeated. */
#define ENTRY(name) \
    __attribute__((used, visibility("hidden"))) void *fight_ptr_##name; \
    __asm__(".pushsection .text." #name ",\"ax\",%progbits\n" \
            ".p2align 2\n.globl " #name "\n.hidden " #name "\n.type " #name ",%function\n" \
            #name ":\n" \
            "  adrp x16, fight_ptr_" #name "\n" \
            "  ldr x16, [x16, :lo12:fight_ptr_" #name "]\n" \
            "  br x16\n" \
            ".size " #name ", .-" #name "\n.popsection\n");
FIGHT_VULKAN_COMMANDS(ENTRY)

static int bind_commands(void *library) {
#define FIND(name) void *new_##name = dlsym(library, #name); if (!new_##name) return 0;
    FIGHT_VULKAN_COMMANDS(FIND)
#undef FIND
#define STORE(name) fight_ptr_##name = new_##name;
    FIGHT_VULKAN_COMMANDS(STORE)
#undef STORE
    return 1;
}

/* libadrenotools quietly loads the device's own driver when it cannot load the chosen file. */
static int file_is_mapped(const char *path) {
    char real[PATH_MAX], line[PATH_MAX + 128];
    if (!realpath(path, real)) return 0;
    FILE *maps = fopen("/proc/self/maps", "r");
    int found = 0;
    while (maps && !found && fgets(line, sizeof line, maps)) found = strstr(line, real) != NULL;
    if (maps) fclose(maps);
    return found;
}

static const char *try_custom(const char *folder, const char *name, const char *hooks) {
    typedef void *(*OpenVulkan)(int, int, const char *, const char *, const char *, const char *, const char *, void **);
    char path[PATH_MAX];
    if (snprintf(path, sizeof path, "%s/libadrenotools.so", hooks) >= (int)sizeof path) return "path";
    void *tools = dlopen(path, RTLD_NOW | RTLD_LOCAL);
    OpenVulkan open = tools ? (OpenVulkan)dlsym(tools, "adrenotools_open_libvulkan") : NULL;
    if (!open) return "loader";
    void *library = open(RTLD_NOW, 1 /* ADRENOTOOLS_DRIVER_CUSTOM */, NULL, hooks, folder, name, NULL, NULL);
    if (!library) return "open";
    PFN_vkCreateInstance create = (PFN_vkCreateInstance)dlsym(library, "vkCreateInstance");
    PFN_vkDestroyInstance destroy = (PFN_vkDestroyInstance)dlsym(library, "vkDestroyInstance");
    PFN_vkEnumeratePhysicalDevices list = (PFN_vkEnumeratePhysicalDevices)dlsym(library, "vkEnumeratePhysicalDevices");
    if (!create || !destroy || !list) return "commands";
    VkApplicationInfo app = {.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO, .apiVersion = VK_API_VERSION_1_1};
    VkInstanceCreateInfo info = {.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO, .pApplicationInfo = &app};
    VkInstance instance = VK_NULL_HANDLE;
    if (create(&info, NULL, &instance) != VK_SUCCESS) return "instance";
    uint32_t count = 0;
    VkResult listed = list(instance, &count, NULL);
    destroy(instance, NULL);
    if (listed != VK_SUCCESS || !count) return "gpu";
    if (snprintf(path, sizeof path, "%s%s", folder, name) >= (int)sizeof path || !file_is_mapped(path)) return "driver";
    return bind_commands(library) ? NULL : "commands";
}

void fight_driver_open(void) {
    const char *folder = getenv("FNR3_DRIVER_DIR"), *name = getenv("FNR3_DRIVER_NAME"), *hooks = getenv("FNR3_DRIVER_HOOKS");
    if (folder && *folder && name && *name && hooks && *hooks) {
        /* Written first: a driver that crashes while it loads is then known to be the cause. */
        fprintf(stderr, "FNR3/1 GPU_DRIVER opening\n");
        fflush(stderr);
        const char *problem = try_custom(folder, name, hooks);
        fprintf(stderr, problem ? "FNR3/1 GPU_DRIVER device %s\n" : "FNR3/1 GPU_DRIVER custom\n", problem);
        fflush(stderr);
        if (!problem) return;
    }
    void *library = dlopen("libvulkan.so", RTLD_NOW | RTLD_LOCAL);
    if (!library || !bind_commands(library)) {
        fprintf(stderr, "FNR3/1 GPU_NO_ADAPTER\nFNR3/1 GPU_INIT_FAILED\n");
        fflush(stderr);
        _Exit(74);
    }
}
#endif
