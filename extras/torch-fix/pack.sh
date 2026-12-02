#!/usr/bin/env bash
# Pack the KernelSU / Magisk module zip from module/.
set -euo pipefail
cd "$(dirname "$0")"
rm -f camera_feature_flashlight-v2.1.zip
python3 - <<'PY'
import os, zipfile, stat
names = ["module.prop", "customize.sh", "post-fs-data.sh"]
with zipfile.ZipFile("camera_feature_flashlight-v2.1.zip", "w", compression=zipfile.ZIP_DEFLATED) as zf:
    for name in names:
        path = os.path.join("module", name)
        info = zipfile.ZipInfo(name)
        info.external_attr = os.stat(path).st_mode << 16
        with open(path, "rb") as f:
            zf.writestr(info, f.read())
print("Wrote camera_feature_flashlight-v2.1.zip")
with zipfile.ZipFile("camera_feature_flashlight-v2.1.zip") as zf:
    zf.printdir()
PY
