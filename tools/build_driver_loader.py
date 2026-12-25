"""Build libadrenotools and its two hook libraries, which let the game open a player's own Adreno Vulkan driver.

The source is third-party/libadrenotools (BSD-2-Clause, trimmed; see its NOTICE.md). No GPU driver is built or shipped.
Usage: build_driver_loader.py --clang <ndk>/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe --output <folder>
"""
import argparse
from pathlib import Path
import subprocess

LIBRARIES = ("libhook_impl.so", "libmain_hook.so", "libadrenotools.so")


def build(clang, out):
    source = Path(__file__).resolve().parents[1] / "third-party/libadrenotools"
    out.mkdir(parents=True, exist_ok=True)
    clangxx = clang.with_name("clang++" + clang.suffix)
    linker = source / "lib/linkernsbypass"
    bypass = [linker / "android_linker_ns.cpp", linker / "elf_soname_patcher.cpp"]
    common = ["--target=aarch64-linux-android30", "-O2", "-fPIC", "-shared", "-Wall", "-Wextra",
              f"-ffile-prefix-map={source}=libadrenotools", f"-ffile-prefix-map={source.as_posix()}=libadrenotools",
              "-I", source / "include", "-I", source / "src", "-I", linker, "-Wl,-z,max-page-size=16384", "-Wl,-s"]
    cxx = [clangxx, *common, "-std=c++17", "-static-libstdc++"]
    subprocess.run([*cxx, "-fvisibility=hidden", "-Wl,-soname,libhook_impl.so", source / "src/hook/hook_impl.cpp", *bypass,
                    "-landroid", "-llog", "-ldl", "-o", out / "libhook_impl.so"], check=True)
    # "-z global" puts the two replaced linker functions ahead of the system's in the hook namespace.
    subprocess.run([clang, *common, "-Wl,-z,global", "-Wl,-soname,libmain_hook.so", source / "src/hook/main_hook.c",
                    "-L" + str(out), "-lhook_impl", "-o", out / "libmain_hook.so"], check=True)
    exports = out / "adrenotools.map"
    exports.write_text("{ global: adrenotools_open_libvulkan; local: *; };\n")
    try:
        subprocess.run([*cxx, "-Wl,-soname,libadrenotools.so", f"-Wl,--version-script={exports}", source / "src/driver.cpp",
                        *bypass, "-landroid", "-llog", "-ldl", "-o", out / "libadrenotools.so"], check=True)
    finally:
        exports.unlink()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--clang", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    build(args.clang.resolve(), args.output.resolve())
    for name in LIBRARIES:
        print(args.output / name, (args.output / name).stat().st_size)
