#!/usr/bin/env bash
set -euo pipefail
bash custom/fetch
sha256sum -c custom/toolchecks.txt
curl --retry 3 -fLsS https://github.com/sabopura/violatv-morphe-patches/releases/download/v1.5.3/violatv-morphe-patches-1.5.3.mpp -o base.mpp
curl --retry 3 -fLsS https://github.com/MorpheApp/morphe-desktop/releases/download/v2.7.0/morphe-desktop-2.7.0-all.jar -o desktop.jar
# Both inputs are pinned and checked again by custom/build.sh before any execution.
