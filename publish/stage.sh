#!/usr/bin/env bash
set -euo pipefail
umask 077
file="ObsidianTV-$(cat VERSION).mpp"
test -f "$file"
test -f morphe-signing.pub
mkdir -p dist
cp "$file" "dist/$file"
bash publish/bundle sign "dist/$file" "$@"
bash publish/bundle verify "dist/$file" morphe-signing.pub
python3 -B publish/metadata.py
(cd dist && sha256sum -c ../SHA256SUMS)
java -cp build/log-check:build/logs io.github.sabopura.violatv.ui.ShareTest "dist/$file"
