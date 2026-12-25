# libadrenotools and linkernsbypass (BSD-2-Clause)

Copyright (c) 2021 Billy Laws. Source: https://github.com/bylaws/libadrenotools (commit 8fae8ce) with its
linkernsbypass submodule. Licenses: [LICENSE](LICENSE), [lib/linkernsbypass/LICENSE](lib/linkernsbypass/LICENSE).

It lets the game open a GPU driver file the player supplies. No driver is included.

Changes in this copy:
- Only the parts that open a custom driver are kept. The GPU memory mapping, turbo and BCn functions, and the file
  redirect and allocation hook libraries, are left out.
- `src/hook/hook_impl.cpp`: when Android exports no vendor namespace to the process, the driver is opened from a copy
  of the default namespace.

Built by `tools/build_driver_loader.py`.
