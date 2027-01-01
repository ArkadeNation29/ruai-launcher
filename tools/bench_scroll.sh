#!/usr/bin/env bash
# Uji A/B kelancaran scroll, otomatis (tanpa scroll manual). Pakai: bash tools/bench_scroll.sh [mode ...]
# Default mode 0 1 2 3 4, 2 kali per mode (RUNS=3 ... untuk lebih banyak). Cek cepat regresi UI: bash tools/bench_scroll.sh 0
# Syarat: APK release terpasang, layar menyala dan tidak terkunci, TIDAK ada jendela mengambang/video lain.
set -u
PKG=com.an29.ruai
MODES=("$@"); [ ${#MODES[@]} -eq 0 ] && MODES=(0 1 2 3 4)
RUNS=${RUNS:-2}
adb get-state >/dev/null 2>&1 || { echo "tidak ada perangkat adb"; exit 1; }
adb shell cmd package compile -m speed -f $PKG >/dev/null   # AOT sama untuk semua mode
read -r W H < <(adb shell wm size | tr -d '\r' | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')
X=$((W / 2)); Y1=$((H * 78 / 100)); Y2=$((H * 30 / 100))
# pemanasan: run pertama setelah compile/install selalu jauh lebih lambat (cache kode dingin); dibuang agar tidak menyesatkan
echo "pemanasan (tidak dicatat)..."
adb shell am force-stop $PKG; sleep 1
adb shell am start -n $PKG/dev.nat.hub.MainActivity --ei tilemode 0 >/dev/null; sleep 8
for i in $(seq 1 8); do adb shell input swipe $X $Y1 $X $Y2 280; sleep 0.25; adb shell input swipe $X $Y2 $X $Y1 280; sleep 0.25; done
printf "%-5s %-4s %7s %7s %5s %5s %5s %5s %7s %8s %9s\n" mode run frames janky% p50 p90 p95 p99 slowUI slowDraw gpu50/90
for m in "${MODES[@]}"; do
  for r in $(seq 1 "$RUNS"); do
    adb shell am force-stop $PKG; sleep 1
    adb shell am start -n $PKG/dev.nat.hub.MainActivity --ei tilemode "$m" >/dev/null; sleep 8   # tunggu selesai dimuat
    adb shell dumpsys gfxinfo $PKG reset >/dev/null
    for i in $(seq 1 10); do adb shell input swipe $X $Y1 $X $Y2 280; sleep 0.25; done   # turun
    for i in $(seq 1 10); do adb shell input swipe $X $Y2 $X $Y1 280; sleep 0.25; done   # naik
    sleep 1
    out=$(adb shell dumpsys gfxinfo $PKG | tr -d '\r')
    num() { echo "$out" | grep -m1 -E "$1" | sed -E 's/^[^:]*:[[:space:]]*([0-9]+).*/\1/'; }   # angka SETELAH titik dua
    jank=$(echo "$out" | grep -m1 '^Janky frames:' | sed -E 's/.*\(([0-9.]+)%\).*/\1/')
    printf "%-5s %-4s %7s %7s %5s %5s %5s %5s %7s %8s %9s\n" "$m" "$r" \
      "$(num '^Total frames rendered')" "$jank" "$(num '^50th percentile')" "$(num '^90th percentile')" \
      "$(num '^95th percentile')" "$(num '^99th percentile')" "$(num '^Number Slow UI thread')" \
      "$(num '^Number Slow issue draw commands')" "$(num '^50th gpu percentile')/$(num '^90th gpu percentile')"
  done
done
adb shell am force-stop $PKG
echo "selesai. Bandingkan janky% dan p50/p90 antar mode (mode 0 = tile saat ini)."
