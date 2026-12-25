"""Every Vulkan call in the renderer must go through native/fight_driver.c.

A direct call missing from its list would link to the system's libvulkan.so and mix two drivers in one frame.
Checks the project's sources; with a runtime archive and llvm-nm it also checks the built objects.
Usage: driver_entry_points.py [libfightnight_runtime.a llvm-nm]
"""
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
listed = set(re.findall(r"X\((vk\w+)\)", (ROOT / "native/fight_driver.c").read_text(encoding="utf-8")))
assert len(listed) > 80, len(listed)
dispatch = (ROOT / "native/vulkan_android_dispatch.h").read_text(encoding="utf-8")
# Commands the dispatch header renames to its own pointers or wrappers never reach the linker as vk*.
renamed = set(re.findall(r"#define\s+(vk\w+)\s", dispatch))
called = set()
for path in [*(ROOT / "native").glob("*.[ch]"), *(ROOT / "patches").glob("*.patch")]:
    if path.name == "fight_driver.c":
        continue
    text = path.read_text(encoding="utf-8", errors="replace")
    if path.suffix == ".patch":
        text = "\n".join(line[1:] for line in text.splitlines() if line.startswith("+") and not line.startswith("+++"))
    called |= set(re.findall(r"(?<![\w\"])(vk[A-Z]\w+)\s*\(", text))
missing = called - listed - renamed
assert not missing, f"Add to FIGHT_VULKAN_COMMANDS: {sorted(missing)}"
if len(sys.argv) == 3:
    symbols = subprocess.check_output([sys.argv[2], "-u", sys.argv[1]], text=True, stderr=subprocess.DEVNULL)
    linked = set(re.findall(r"\b(vk[A-Z]\w+)\b", symbols))
    assert linked and linked == listed, (sorted(linked - listed), sorted(listed - linked))
print(f"All Vulkan calls use the selected driver ({len(listed)} entry points).")
