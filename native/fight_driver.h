/* Choose the Vulkan driver before the first Vulkan call. Elsewhere the calls stay linked to the system loader. */
#pragma once
#if defined(__ANDROID__) && defined(__aarch64__)
void fight_driver_open(void);
#else
static inline void fight_driver_open(void) {}
#endif
