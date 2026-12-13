#!/usr/bin/env bash
# Copy custom/overlay onto a wallpaper-video checkout. Creates custom/fork if FORK is unset
# and that directory is not already a launcher tree.
set -euo pipefail
CUSTOM="$(cd "$(dirname "$0")/.." && pwd)"
FORK="${FORK:-$CUSTOM/fork}"
if [ ! -f "$FORK/launcher/app/build.gradle" ]; then
  echo "cloning wallpaper-video into $FORK" >&2
  git clone --branch wallpaper-video --depth 1 https://github.com/dev-bhaskar8/cleanyourtv.git "$FORK"
fi
cd "$CUSTOM/overlay"
find . -type f | while IFS= read -r file; do
  mkdir -p "$FORK/$(dirname "$file")"
  cp "$CUSTOM/overlay/$file" "$FORK/$file"
done
chmod +x "$FORK/tools/theme.sh"
REPO="$(cd "$CUSTOM/.." && pwd)"
if [ -d "$REPO/tools/venv" ]; then
  ln -sfn "$REPO/tools/venv" "$FORK/tools/venv"
fi
echo "overlay applied to $FORK"
