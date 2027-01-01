#!/usr/bin/env python3
"""Impor shortcut Lemuroid yang kamu buat (pin) menjadi daftar ID untuk GameRack: /storage/emulated/0/Games/misc/lemuroid-ids.txt.

Alur: (1) di Lemuroid, tekan lama game -> buat shortcut (pin), (2) jalankan skrip ini dari komputer, HP tersambung adb.
  python3 tools/lemuroid_ids.py              # tampilkan rencana saja (tidak menulis apa pun)
  python3 tools/lemuroid_ids.py --write      # gabungkan dengan daftar yang sudah ada, cadangkan lama, tulis ke HP
  python3 tools/lemuroid_ids.py --from-file dump.txt   # baca keluaran `adb shell dumpsys shortcut` dari berkas (uji/offline)
  --debug  tampilkan baris mentah yang dikenali (berguna bila format dumpsys di HP-mu berbeda)
Aturan: ID yang sudah ada TIDAK dihapus (mis. shortcut sudah dilepas dari layar utama); label lama dipertahankan kecuali --refresh-labels."""
import argparse, re, subprocess, sys, tempfile, os

DEVICE_FILE = "/storage/emulated/0/Games/misc/lemuroid-ids.txt"
PKG = "com.swordfish.lemuroid"
LABEL_END = r"(?:, (?:resId=|resName=|longLabel=|fullLabel=|disabledMessage=|categories=|icon=|rank=|timestamp=|intents=)|\}$|$)"

def adb(*args, check=True):
    r = subprocess.run(["adb", *args], capture_output=True, text=True)
    if check and r.returncode != 0: sys.exit("adb gagal: %s\n%s" % (" ".join(args), r.stderr.strip()))
    return r.stdout

def clean_label(s):
    return re.sub(r"[|\r\n]+", " / ", s).strip()

def _id_from(raw, chunk):
    """ID game numerik: 'game_26' -> 26 (format asli Lemuroid), '26' -> 26; selain itu dari deep link .../play-game/id/<n> bila ada."""
    m = re.fullmatch(r"(?:game_)?(\d+)", raw)
    if m: return m.group(1)
    d = re.search(r"play-game/id/(\d+)", chunk)
    return d.group(1) if d else None

def parse_dumpsys(text, pkg=PKG):
    """Kembalikan {id(str angka): label}. Mengenali tiap blok 'ShortcutInfo {id=..., ...' baik format beberapa baris (satu bidang per
    baris, seperti di HP Nat) maupun satu baris panjang. Hanya paket [pkg]; label dari shortLabel, lalu longLabel."""
    out = {}
    for chunk in re.split(r"(?=ShortcutInfo \{)", text):
        if not chunk.startswith("ShortcutInfo {"): continue
        m = re.match(r"ShortcutInfo \{id=([^,\s}]+)", chunk)
        if not m: continue
        owner = re.search(r"packageName=(\S+?)(?:,|\s|$)", chunk)
        if not owner or owner.group(1) != pkg: continue
        sid = _id_from(m.group(1), chunk)
        if not sid: continue
        label = ""
        for field in ("shortLabel", "longLabel", "fullLabel"):
            lab = re.search(field + r"=(.*?), resId=", chunk)
            cand = clean_label(lab.group(1)) if lab else ""
            if cand and cand.lower() != "null": label = cand; break
        if label: out.setdefault(sid, label)
    return out

def parse_ids_file(text):
    out = {}
    for line in text.splitlines():
        i = line.find("|")
        if i <= 0: continue
        sid, label = line[:i].strip(), line[i + 1:].strip()
        if sid.isdigit() and label: out.setdefault(sid, label)
    return out

def merge(existing, found, refresh_labels=False):
    """Gabungkan: tak ada yang dihapus. Mengembalikan (hasil, baru, label_berubah)."""
    res = dict(existing)
    new, changed = [], []
    for sid, label in found.items():
        if sid not in res: res[sid] = label; new.append(sid)
        elif refresh_labels and res[sid] != label: changed.append((sid, res[sid], label)); res[sid] = label
    return res, new, changed

def render(ids):
    return "".join("%s|%s\n" % (sid, ids[sid]) for sid in sorted(ids, key=lambda s: (ids[s].lower(), int(s))))

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--write", action="store_true"); ap.add_argument("--from-file")
    ap.add_argument("--refresh-labels", action="store_true"); ap.add_argument("--debug", action="store_true")
    a = ap.parse_args()
    dump = open(a.from_file, encoding="utf-8", errors="replace").read() if a.from_file else adb("shell", "dumpsys", "shortcut")
    found = parse_dumpsys(dump)
    if a.debug:
        blocks = [c for c in re.split(r"(?=ShortcutInfo \{)", dump) if c.startswith("ShortcutInfo {") and "packageName=%s" % PKG in c]
        print("blok ShortcutInfo untuk %s: %d" % (PKG, len(blocks)))
        for c in blocks[:2]: print("  " + c.splitlines()[0][:120])
    if not found:
        sys.exit("Tidak ada shortcut %s yang dikenali. Pastikan ada shortcut game yang di-pin dari Lemuroid.\n"
                 "Bila sudah ada, jalankan lagi dengan --debug dan kirim keluarannya (format dumpsys di HP bisa berbeda)." % PKG)
    existing_txt = "" if a.from_file else adb("shell", "cat", DEVICE_FILE, check=False)
    existing = parse_ids_file(existing_txt)
    res, new, changed = merge(existing, found, a.refresh_labels)
    print("shortcut terbaca: %d | daftar lama: %d | baru: %d | label berubah: %d | total sesudah: %d" % (len(found), len(existing), len(new), len(changed), len(res)))
    for sid in sorted(new, key=int)[:40]: print("  + %s|%s" % (sid, res[sid]))
    for sid, o, n in changed[:20]: print("  ~ %s: %s -> %s" % (sid, o, n))
    if not a.write:
        print("\nBelum menulis apa pun. Tambahkan --write untuk menyimpan ke HP."); return
    if not new and not changed: print("Tidak ada perubahan."); return
    if existing_txt.strip(): adb("shell", "cp", DEVICE_FILE, DEVICE_FILE + ".bak")
    with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False, encoding="utf-8") as f: f.write(render(res)); tmp = f.name
    try:
        adb("shell", "mkdir", "-p", os.path.dirname(DEVICE_FILE)); adb("push", tmp, DEVICE_FILE)
    finally: os.unlink(tmp)
    print("Tertulis: %s (cadangan lama: %s.bak). Buka GameRack lalu Kelola -> Deteksi game." % (DEVICE_FILE, DEVICE_FILE))

if __name__ == "__main__":
    main()
