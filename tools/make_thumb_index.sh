#!/usr/bin/env bash
# Membuat indeks nama gambar libretro-thumbnails per sistem (tanpa mengunduh gambarnya).
# Hasil: <outdir>/<Repo>.txt, satu baris per game: "<nama>\t<flag>" dengan flag B = ada boxart, L = ada logo.
# Pemakaian: ./make_thumb_index.sh <outdir>
set -euo pipefail
OUT="${1:?pemakaian: $0 <outdir>}"
mkdir -p "$OUT"
REPOS=(
  Nintendo_-_Nintendo_Entertainment_System
  Nintendo_-_Super_Nintendo_Entertainment_System
  Nintendo_-_Game_Boy
  Nintendo_-_Game_Boy_Color
  Nintendo_-_Game_Boy_Advance
  Sega_-_Master_System_-_Mark_III
  Sega_-_Mega_Drive_-_Genesis
  Sega_-_Game_Gear
  NEC_-_PC_Engine_-_TurboGrafx_16
  NEC_-_PC_Engine_CD_-_TurboGrafx-CD
  Sony_-_PlayStation_Portable
  Nintendo_-_GameCube
  Nintendo_-_Wii
  Sony_-_PlayStation
)
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
for r in "${REPOS[@]}"; do
  git clone --quiet --depth 1 --filter=blob:none --no-checkout "https://github.com/libretro-thumbnails/$r.git" "$TMP/$r"
  git -C "$TMP/$r" ls-tree -r -z --name-only HEAD | python3 -c '
import sys
b, l = set(), set()
for p in sys.stdin.buffer.read().decode("utf-8").split("\0"):
    if p.startswith("Named_Boxarts/") and p.endswith(".png"): b.add(p[14:-4])
    elif p.startswith("Named_Logos/") and p.endswith(".png"): l.add(p[12:-4])
for n in sorted(b | l, key=str.lower):
    print(n + "\t" + ("B" if n in b else "") + ("L" if n in l else ""))
' > "$OUT/$r.txt"
  echo "$r: $(wc -l < "$OUT/$r.txt") nama"
done
