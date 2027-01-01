#!/usr/bin/env python3
"""Selidiki emulator di HP lewat adb: cari intent/cara membukanya dari luar, lalu keluarkan baris EmuSource untuk Games.kt.

Pakai (HP tersambung adb; dari root proyek supaya bisa membaca Games.kt):
  python3 tools/emu_probe.py survey                    # LANGKAH 1: cek semua emulator terpasang sekaligus, satu baris vonis per app
  python3 tools/emu_probe.py installed                 # emulator terpasang (dan mana yang sudah didukung Hub)
  python3 tools/emu_probe.py probe org.ppsspp.ppsspp   # activity VIEW, skema, MIME, ekstensi + usulan baris EmuSource
  python3 tools/emu_probe.py who gba                   # siapa yang mau membuka .gba (atau: who application/x-iso9660-image)
  python3 tools/emu_probe.py launch org.ppsspp.ppsspp/.PpssppActivity --rom /storage/emulated/0/Games/PSP/x.iso
  python3 tools/emu_probe.py launch com.retroarch/com.retroarch.browser.retroactivity.RetroActivityFuture \\
        --es ROM=/storage/emulated/0/Games/x.gba --es LIBRETRO=/data/data/com.retroarch/cores/mgba_libretro_android.so
  python3 tools/emu_probe.py known                     # petunjuk cara buka beberapa emulator populer (BELUM terverifikasi)
  python3 tools/emu_probe.py --selftest                # uji pengurai tanpa perangkat
Opsi umum: -s SERIAL (bila ada lebih dari satu perangkat), --repo DIR (letak proyek, bawaan: direktori kini).

Catatan: Hub membuka ROM dengan ACTION_VIEW + URI content:// (FileProvider) + izin baca sementara, atau URI dokumen pohon SAF
untuk image CD. Dari shell adb hanya bisa file:// atau ekstra, jadi `launch` cocok untuk emulator yang menerima path/ekstra;
bila hanya mau content://, ujilah langsung dari Hub setelah menambah baris EmuSource.
"""
import argparse, pathlib, re, shlex, subprocess, sys, time

ADB = ["adb"]

# Petunjuk dari ingatan, BUKAN hasil uji: selalu verifikasi dengan `probe` dan `launch` di perangkat sendiri.
KNOWN = [
    # (nama, paket, activity, cara, catatan)
    ("PCE.emu (dan keluarga Imagine: GBA.emu, NES.emu, MD.emu, ...)", "com.PceEmu", "com.imagine.BaseActivity", "VIEW + data",
     "Sudah terbukti di Hub. Emulator Imagine lain kemungkinan memakai pola activity yang sama; cek paketnya dengan `installed`."),
    ("Lemuroid", "com.swordfish.lemuroid", "-", "deep link lemuroid://.../play-game/id/{id}", "Sudah didukung Hub (ID dari file)."),
    ("RetroArch", "com.retroarch / com.retroarch.aarch64 / com.retroarch.ra32", "com.retroarch.browser.retroactivity.RetroActivityFuture",
     "ekstra string ROM, LIBRETRO (path core .so), CONFIGFILE", "Butuh pemetaan platform -> core; perlu perubahan kode di Hub (bukan sekadar satu baris)."),
    ("PPSSPP", "org.ppsspp.ppsspp / org.ppsspp.ppssppgold", "org.ppsspp.ppsspp.PpssppActivity", "VIEW + data (file/content)", ""),
    ("Dolphin", "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.ui.main.MainActivity", "ekstra AutoStartFile (path)", "Nama ekstra bisa berubah antar versi."),
    ("DuckStation", "com.github.stenzek.duckstation", ".EmulationActivity", "ekstra bootPath", "Versi baru mungkin berbeda."),
    ("NetherSX2 / AetherSX2", "xyz.aethersx2.android", ".EmulationActivity", "ekstra bootPath", ""),
    ("melonDS", "me.magnum.melonds", "(lihat probe)", "action me.magnum.melonds.LAUNCH_ROM + ekstra uri", ""),
    ("Citra / Lime3DS / Azahar", "org.citra.citra_emu / io.github.lime3ds.android / org.azahar_emu.azahar", ".activities.EmulationActivity", "VIEW + data", "Paket tiap fork berbeda."),
]

HINT_RE = re.compile(r"emu|retro|dolphin|ppsspp|citra|lime3ds|azahar|duckstation|sx2|melon|mgba|flycast|redream|yaba|mupen|drastic|"
                     r"vita3k|skyline|cemu|rpcs3|lemuroid|snes|nes\b|gba|n64|psx|ps2|sega|genesis|mame|scummvm|dosbox|winlator|ds\b|3ds", re.I)

# ---------- adb ----------
def adb(*args, timeout=30, check=False):
    try:
        r = subprocess.run(ADB + list(args), capture_output=True, text=True, timeout=timeout)
    except FileNotFoundError:
        sys.exit("Perintah `adb` tidak ditemukan di PATH (pasang android-platform-tools).")
    if check and r.returncode:
        sys.exit("adb gagal: " + (r.stderr.strip() or r.stdout.strip()))
    return r.stdout + (("\n" + r.stderr) if r.returncode and r.stderr else "")

def sh(cmd, **kw):
    return adb("shell", cmd, **kw)

def sh_args(args, **kw):
    return sh(" ".join(shlex.quote(a) for a in args), **kw)

# ---------- pengurai ----------
FILTER_RE = re.compile(r"^\s+[0-9a-f]{4,8}\s+([\w.]+)/([\w.$]+)\s+filter\s+([0-9a-f]+)")
ATTR_RE = re.compile(r'^\s+(Action|Category|Scheme|Authority|Path|PathPrefix|PathPattern|PathSuffix|PathAdvancedPattern|Type):\s*"?(.*?)"?\s*$')
TABLE_RE = re.compile(r"^\s*(\w+) Resolver Table:")

def parse_dumpsys_activities(text):
    """-> {komponen 'pkg/Kelas': [filter,...]}, tiap filter = dict(actions, categories, schemes, types, paths, authorities)."""
    out, cur, in_act, seen = {}, None, False, set()
    for line in text.splitlines():
        t = TABLE_RE.match(line)
        if t:
            in_act, cur = (t.group(1) == "Activity"), None
            continue
        if not in_act:
            continue
        m = FILTER_RE.match(line)
        if m:
            pkg, cls, h = m.groups()
            comp = f"{pkg}/{cls}"
            if (comp, h) in seen:        # filter yang sama muncul di beberapa bagian tabel (Schemes, MIME Types, ...)
                cur = None
                continue
            seen.add((comp, h))
            cur = dict(actions=set(), categories=set(), schemes=set(), types=set(), paths=set(), authorities=set())
            out.setdefault(comp, []).append(cur)
            continue
        a = ATTR_RE.match(line)
        if a and cur is not None:
            k, v = a.groups()
            if k == "Authority":
                hm = re.search(r'"([^"]*)"', line)
                v = hm.group(1) if hm else v
            key = {"Action": "actions", "Category": "categories", "Scheme": "schemes", "Type": "types", "Authority": "authorities"}.get(k, "paths")
            cur[key].add(v)
    return out

def exts_from_paths(paths):
    found = set()
    for p in paths:
        s = p.replace("\\", "")
        s = re.sub(r"\[(\w)\w\]", lambda m: m.group(1).lower(), s)
        found.update(re.findall(r"\.([a-z0-9]{1,6})(?=$|\.\*|[^a-z0-9])", s.lower()))
    found.discard("")
    return found

def summarize(filters_by_comp):
    rows = []
    for comp, fs in filters_by_comp.items():
        view = [f for f in fs if "android.intent.action.VIEW" in f["actions"]]
        launcher = any("android.intent.category.LAUNCHER" in f["categories"] for f in fs)
        if not view and not launcher:
            continue
        schemes = set().union(*(f["schemes"] for f in view)) if view else set()
        types = set().union(*(f["types"] for f in view)) if view else set()
        paths = set().union(*(f["paths"] for f in view)) if view else set()
        custom = sorted(s for s in schemes if s not in ("content", "file", "http", "https", "ftp", ""))
        rows.append(dict(
            comp=comp, view=bool(view), launcher=launcher,
            default=any("android.intent.category.DEFAULT" in f["categories"] for f in view),
            hosts=sorted(set().union(*(f["authorities"] for f in view))) if view else [],
            schemes=sorted(schemes), types=sorted(types), exts=sorted(exts_from_paths(paths)), paths=sorted(paths), deeplinks=custom,
            other_actions=sorted({a for f in fs for a in f["actions"]} - {"android.intent.action.VIEW", "android.intent.action.MAIN"}),
        ))
    return rows

def parse_query_brief(text):
    """Keluaran `cmd package query-activities --brief`: ambil baris komponen pkg/Kelas."""
    return [m.group(1) for line in text.splitlines() if (m := re.match(r"^\s*([\w.]+/[\w.$]+)\s*$", line))]

def parse_resumed(text):
    m = re.search(r"(?:mResumedActivity|topResumedActivity|ResumedActivity)[:=]\s*ActivityRecord\{\S+ u\d+ ([\w.]+)/([\w.$]+)", text)
    return (m.group(1), m.group(2)) if m else None

def short(comp, pkg):
    p, _, c = comp.partition("/")
    return "." + c[len(p):].lstrip(".") if c.startswith(p) else c

def deeplink_template(row):
    """Bila ada filter deep link dengan path glob '/.../.*' -> 'skema://host/.../{id}'; selain itu None (mis. login, buka leanback)."""
    for p in row["paths"]:
        m = re.search(r"GLOB:\s*(/[^}]*\.\*)", p)
        if m and row["deeplinks"]:
            host = row["hosts"][0] if row["hosts"] else "<host>"
            return f'{row["deeplinks"][0]}://{host}{m.group(1)[:-2]}{{id}}'
    return None

def kotlin_line(pkg, row):
    ident = re.sub(r"[^a-z0-9]", "", pkg.split(".")[-1].lower()) or "emu"
    cls = row["comp"].split("/", 1)[1]
    cls = pkg + cls if cls.startswith(".") else cls
    exts = ", ".join(f'"{e}"' for e in row["exts"])
    if row["deeplinks"]:
        tpl = deeplink_template(row)
        if tpl is None:
            return None
        return (f'EmuSource(id = "{ident}", name = "{ident}", pkg = "{pkg}", idFile = "misc/{ident}-ids.txt",\n'
                f'    deepLink = "{tpl}",\n    trackClass = "<activity game; isi setelah `launch`>", platforms = listOf(/* id platform */)),')
    note = "" if exts else "   // ekstensi tidak ada di intent filter: isi manual dari dokumentasi emulatornya"
    return f'EmuSource("{ident}", "{ident}", "{pkg}", "{cls}", setOf({exts}), platforms = listOf(/* id platform */)),{note}'

def supported_from_repo(repo):
    p = pathlib.Path(repo) / "app/src/main/java/dev/nat/hub/Games.kt"
    if not p.exists():
        return {}
    pat = re.compile(r'EmuSource\(\s*(?:id\s*=\s*)?"([^"]+)"\s*,\s*(?:name\s*=\s*)?"([^"]+)"\s*,\s*(?:pkg\s*=\s*)?"([^"]+)"')
    return {m.group(3): (m.group(1), m.group(2)) for m in pat.finditer(p.read_text(encoding="utf-8"))}

# ---------- perintah ----------
def cmd_installed(a):
    out = sh("pm list packages -3", check=True)
    pkgs = sorted(l.split(":", 1)[1].strip() for l in out.splitlines() if l.startswith("package:"))
    known_pkgs = {p.strip() for _, ps, *_ in KNOWN for p in ps.split("/")}
    sup = supported_from_repo(a.repo)
    print(f"{len(pkgs)} aplikasi pihak ketiga. Yang mirip emulator:\n")
    hit = 0
    for p in pkgs:
        if p in sup:
            print(f"  [didukung Hub: {sup[p][0]}]  {p}"); hit += 1
        elif p in known_pkgs:
            print(f"  [ada di daftar known]       {p}"); hit += 1
        elif HINT_RE.search(p):
            print(f"  [mirip emulator]            {p}"); hit += 1
    if not hit:
        print("  (tidak ada)")
    print("\nLanjut: python3 tools/emu_probe.py probe <paket>")

def cmd_probe(a):
    pkg = a.package
    text = sh(f"dumpsys package {shlex.quote(pkg)}", timeout=60)
    if "Unable to find package" in text or not text.strip():
        sys.exit(f"Paket {pkg} tidak ditemukan di perangkat.")
    rows = summarize(parse_dumpsys_activities(text))
    if not rows:
        sys.exit("Tidak ada activity VIEW/launcher yang terbaca (output dumpsys kosong?).")
    print(f"== {pkg} ==")
    for r in rows:
        tags = [t for t, on in (("VIEW", r["view"]), ("LAUNCHER", r["launcher"]), ("DEFAULT", r["default"])) if on]
        print(f"\n{r['comp']}   [{' '.join(tags)}]")
        if r["schemes"]: print("   skema :", ", ".join(r["schemes"]))
        if r["types"]: print("   MIME  :", ", ".join(r["types"]))
        if r["exts"]: print("   ekstensi di path:", ", ".join(r["exts"]))
        elif r["paths"]: print("   path  :", ", ".join(r["paths"][:6]))
        if r["deeplinks"]: print("   DEEP LINK skema:", ", ".join(r["deeplinks"]))
        if r["hosts"]: print("   host  :", ", ".join(r["hosts"]))
        tpl = deeplink_template(r)
        if tpl: print("   templat deep link:", tpl)
        if r["other_actions"]: print("   action lain:", ", ".join(r["other_actions"]))
    cands = [r for r in rows if r["view"] and r["default"]]
    print("\n-- usulan baris Games.kt (uji dulu dengan `launch`) --")
    for r in (cands or [r for r in rows if r["view"]]) or []:
        line = kotlin_line(pkg, r)
        if line: print(line)
    if not any(r["view"] for r in rows):
        print("(tidak ada activity VIEW. Artinya emulator ini tidak punya cara resmi dibuka per game lewat intent.)")
        if any(r["launcher"] for r in rows):
            print("Yang bisa dilakukan sekarang: tambahkan sebagai APLIKASI biasa lewat tombol + di Kelola game (membuka app-nya; waktu main app dihitung).")
        print("Per game baru mungkin bila emulatornya membaca ekstra/deep link: cari `getIntent`/`getStringExtra` di kodenya, atau minta penulisnya menambah.")
    print("\nCatatan: exported/permission tidak tercantum di dumpsys. Bila `launch` gagal 'Permission Denial', activity tidak exported.")

def adb_bytes(*args, timeout=60):
    try:
        return subprocess.run(ADB + list(args), capture_output=True, timeout=timeout).stdout
    except FileNotFoundError:
        sys.exit("Perintah `adb` tidak ditemukan di PATH (pasang android-platform-tools).")

# Deep link bawaan SDK (login, iklan, dsb.) bukan cara membuka game; diabaikan saat memberi vonis.
NOISE_SCHEME = re.compile(r"^(fb\d+|fbconnect|genericidp|recaptcha|firebase.*|msauth.*|com\.googleusercontent\..*|twitterkit.*|line3rdp.*|kakao\d+|vk\d+|tiktok.*|snssdk.*)$")
NOISE_CLASS = ("com.google.", "com.facebook.", "com.applovin.", "com.unity3d.", "com.vungle.", "com.ironsource.", "com.adcolony.", "com.mbridge.", "com.bytedance.", "com.twitter.")

def verdict(pkg, rows, known_pkgs=()):
    """-> (urutan, label, keterangan) untuk satu paket, dari ringkasan activity-nya."""
    for r in rows:
        if r["view"] and r["default"] and ({"content", "file"} & set(r["schemes"])):
            det = ("ekstensi: " + ", ".join(r["exts"])) if r["exts"] else ("MIME: " + ", ".join(r["types"][:3]) if r["types"] else "tanpa ekstensi/MIME terdaftar")
            cls = r["comp"].split("/", 1)[1]
            owner = None if cls.startswith(".") else next((k for k in known_pkgs if k != pkg and cls.startswith(k + ".")), None)
            note = f"  [kelas dari {owner}: kemungkinan klon/repack]" if owner else ""
            return 1, "VIEW file/content", f"{cls}  ({det}){note}"
    dl = sorted({d for r in rows if not r["comp"].split("/", 1)[1].startswith(NOISE_CLASS) for d in r["deeplinks"] if not NOISE_SCHEME.match(d)})
    if dl:
        return 2, "DEEP LINK", "skema: " + ", ".join(dl)
    if any(r["launcher"] for r in rows):
        return 3, "HANYA LAUNCHER", "tambah lewat tombol + di Kelola game (tanpa per-game)"
    return 4, "tidak terbaca", ""

def cmd_survey(a):
    out = sh("pm list packages -3", check=True)
    allp = sorted(l.split(":", 1)[1].strip() for l in out.splitlines() if l.startswith("package:"))
    known_pkgs = {p.strip() for _, ps, *_ in KNOWN for p in ps.split("/")}
    pkgs = allp if a.all else [p for p in allp if p in known_pkgs or HINT_RE.search(p)]
    if not pkgs:
        sys.exit("Tidak ada paket yang mirip emulator. Coba `survey --all` (semua app pihak ketiga).")
    print(f"Memeriksa {len(pkgs)} paket...", file=sys.stderr)
    from concurrent.futures import ThreadPoolExecutor
    with ThreadPoolExecutor(6) as ex:
        texts = list(ex.map(lambda p: sh(f"dumpsys package {shlex.quote(p)}", timeout=90), pkgs))
    sup = supported_from_repo(a.repo)
    res = sorted((verdict(p, summarize(parse_dumpsys_activities(t)), known_pkgs) + (p,) for p, t in zip(pkgs, texts)), key=lambda x: (x[0], x[3]))
    width = max(len(r[3]) for r in res)
    for rank, label, det, pkg in res:
        mark = f"  [didukung Hub: {sup[pkg][0]}]" if pkg in sup else ""
        print(f"{pkg:<{width}}  {label:<17} {det}{mark}")
    print("\nLangkah berikut per vonis:\n"
          "  VIEW file/content -> `probe <paket>` untuk usulan baris EmuSource, lalu `launch <paket/activity> --rom <path>`\n"
          "  DEEP LINK         -> `probe <paket>`; lihat templat deep linknya\n"
          "  HANYA LAUNCHER    -> tombol + di Kelola game (membuka app-nya; per game belum bisa)")

def cmd_who(a):
    arg = a.what.lower().lstrip(".")
    mimes = [arg] if "/" in arg else ["*/*", "application/octet-stream"]
    ext = "bin" if "/" in arg else arg
    uris = [f"file:///sdcard/Games/test.{ext}", f"content://dev.nat.hub.fileprovider/roms/test.{ext}"]
    print(f"Siapa yang membuka VIEW untuk {arg}:\n")
    for uri in uris:
        for mime in mimes:
            out = sh_args(["cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.VIEW", "-d", uri, "-t", mime])
            comps = parse_query_brief(out)
            print(f"  {uri}  [{mime}]")
            print("     " + ("\n     ".join(comps) if comps else "(tidak ada)"))
    print("\nHanya yang punya filter cocok yang muncul; activity yang tidak exported tetap tidak bisa dipanggil dari luar.")

def build_am(a):
    comp = a.component
    args = ["am", "start", "-W", "-a", a.action, "-n", comp]
    data, mime = a.data, a.mime
    if a.rom:
        data = data or "file://" + a.rom
        mime = mime or "*/*"
    if data: args += ["-d", data]
    if mime: args += ["-t", mime]
    for kv in a.es or []: k, _, v = kv.partition("="); args += ["--es", k, v]
    for kv in a.ez or []: k, _, v = kv.partition("="); args += ["--ez", k, v]
    for kv in a.ei or []: k, _, v = kv.partition("="); args += ["--ei", k, v]
    if a.clear_task: args += ["--activity-clear-task"]
    return args

def log_filter(pkg, extra=None):
    """Regex (tanpa peduli huruf besar-kecil) untuk baris logcat yang relevan dengan peluncuran/crash emulator."""
    base = rf"{re.escape(pkg)}|AndroidRuntime|FATAL|Fatal signal|SIGSEGV|SIGABRT|backtrace|tombstone|Permission Denial|SecurityException|ActivityNotFound|FileUriExposed|libc|DEBUG"
    return re.compile(base + (("|" + extra) if extra else ""), re.I)

def cmd_launch(a):
    comp = a.component
    pkg = comp.split("/")[0]
    args = build_am(a)
    print("$ adb shell " + " ".join(shlex.quote(x) for x in args))
    if a.dry_run:
        return
    sh("logcat -c")
    print(sh_args(args, timeout=45).strip())
    time.sleep(a.wait)
    res = parse_resumed(sh("dumpsys activity activities", timeout=45))
    if a.shot:
        pathlib.Path(a.shot).write_bytes(adb_bytes("exec-out", "screencap", "-p"))
        print(f"Foto layar disimpan: {a.shot}")
    print()
    if res:
        ok = res[0] == pkg
        print(f"Activity di layar: {res[0]}/{res[1]}  -> " + ("paket cocok (kemungkinan berhasil)" if ok else "paket LAIN (gagal atau dialihkan)"))
        if ok:
            print(f"Usulan trackClass (waktu main hanya dihitung di activity ini): \"{res[1]}\"")
    else:
        print("Tidak bisa membaca activity yang sedang tampil.")
    if a.alive > 0:
        time.sleep(a.alive)
        alive = bool(sh(f"pidof {shlex.quote(pkg)}").strip())
        print(f"Proses {pkg} setelah {a.wait + a.alive:g} detik: " + ("MASIH HIDUP" if alive else "SUDAH MATI (kemungkinan crash/keluar sendiri; lihat log di bawah)"))
    log = sh(f"logcat -d -t 1500 -v brief *:{a.level}", timeout=60)
    rx = log_filter(pkg, a.log)
    keep = [l for l in log.splitlines() if rx.search(l)]
    print("\nLog peringatan/kesalahan terkait:" if keep else "\nTidak ada peringatan terkait di logcat.")
    for l in keep[-a.lines:]:
        print("  " + l[:220])

def cmd_known(_a):
    print("PETUNJUK dari ingatan Claude, BUKAN hasil uji. Nama paket/activity/ekstra bisa berbeda antar versi dan fork.\n"
          "Selalu cek dengan `probe` lalu `launch` di perangkat sendiri.\n")
    for name, pkg, act, how, note in KNOWN:
        print(f"* {name}\n    paket   : {pkg}\n    activity: {act}\n    cara    : {how}" + (f"\n    catatan : {note}" if note else "") + "\n")

# ---------- uji pengurai ----------
SAMPLE_DUMPSYS = """\
Activity Resolver Table:
  Schemes:
      content:
        1a2b3c4 org.emu.test/.MainActivity filter 5d6e7f8
          Action: "android.intent.action.VIEW"
          Category: "android.intent.category.DEFAULT"
          Scheme: "content"
          Scheme: "file"
          Type: "*/*"
          Path: "/.*\\\\.gba"
          Path: "/.*\\\\.[iI][sS][oO]"
      lemuroid:
        2b3c4d5 org.emu.test/.DeepActivity filter 6e7f809
          Action: "android.intent.action.VIEW"
          Category: "android.intent.category.BROWSABLE"
          Scheme: "lemuroid"
          Authority: "org.emu.test": -1
          Path: "PatternMatcher{GLOB: /play-game/id/.*}"
  MIME Types:
      */*:
        1a2b3c4 org.emu.test/.MainActivity filter 5d6e7f8
          Action: "android.intent.action.VIEW"
  Non-Data Actions:
      android.intent.action.MAIN:
        3c4d5e6 org.emu.test/.MainActivity filter 7f80910
          Action: "android.intent.action.MAIN"
          Category: "android.intent.category.LAUNCHER"
Receiver Resolver Table:
  Non-Data Actions:
      x:
        4d5e6f7 org.emu.test/.Boot filter 8091a21
          Action: "android.intent.action.VIEW"
"""

def selftest():
    parsed = parse_dumpsys_activities(SAMPLE_DUMPSYS)
    assert set(parsed) == {"org.emu.test/.MainActivity", "org.emu.test/.DeepActivity"}, parsed.keys()
    assert len(parsed["org.emu.test/.MainActivity"]) == 2          # filter VIEW (sekali, tidak ganda) + filter LAUNCHER
    rows = {r["comp"]: r for r in summarize(parsed)}
    main = rows["org.emu.test/.MainActivity"]
    assert main["view"] and main["launcher"] and main["default"]
    assert main["exts"] == ["gba", "iso"], main["exts"]
    assert main["schemes"] == ["content", "file"] and main["types"] == ["*/*"]
    deep = rows["org.emu.test/.DeepActivity"]
    assert deep["deeplinks"] == ["lemuroid"] and deep["hosts"] == ["org.emu.test"], deep
    assert deeplink_template(deep) == "lemuroid://org.emu.test/play-game/id/{id}", deeplink_template(deep)
    assert 'deepLink = "lemuroid://org.emu.test/play-game/id/{id}"' in kotlin_line("org.emu.test", deep)
    line = kotlin_line("org.emu.test", main)
    assert '"org.emu.test", "org.emu.test.MainActivity"' in line and 'setOf("gba", "iso")' in line, line
    assert parse_query_brief("priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true\n  org.emu.test/.MainActivity\n") == ["org.emu.test/.MainActivity"]
    assert parse_resumed("  mResumedActivity: ActivityRecord{1a2 u0 org.emu.test/.MainActivity t55}") == ("org.emu.test", ".MainActivity")
    assert parse_resumed("  topResumedActivity=ActivityRecord{9f u0 com.x/com.x.Game t1}") == ("com.x", "com.x.Game")
    assert exts_from_paths({"/.*\\\\.[nN][eE][sS]"}) == {"nes"}
    ns = argparse.Namespace(component="p/.A", action="android.intent.action.VIEW", data=None, mime=None, rom="/sdcard/a b.gba",
                            es=["K=v"], ez=None, ei=None, clear_task=False)
    am = build_am(ns)
    assert am[-5:] == ["-t", "*/*", "--es", "K", "v"] and "file:///sdcard/a b.gba" in am, am
    import io, contextlib
    # survey: paket palsu (deep link + hanya launcher)
    launcher_only = "Activity Resolver Table:\n  Non-Data Actions:\n      android.intent.action.MAIN:\n        1a2b3c4 com.foo.retro/.Main filter 5d6e7f8\n          Action: \"android.intent.action.MAIN\"\n          Category: \"android.intent.category.LAUNCHER\"\n"
    firebase_only = ("Activity Resolver Table:\n  Schemes:\n      genericidp:\n        1a1a1a1 com.baz.emu/com.google.firebase.auth.internal.GenericIdpActivity filter 2b2b2b2\n"
                     "          Action: \"android.intent.action.VIEW\"\n          Category: \"android.intent.category.DEFAULT\"\n          Scheme: \"genericidp\"\n"
                     "  Non-Data Actions:\n      android.intent.action.MAIN:\n        3c3c3c3 com.baz.emu/.Main filter 4d4d4d4\n"
                     "          Action: \"android.intent.action.MAIN\"\n          Category: \"android.intent.category.LAUNCHER\"\n")
    def fake3(cmd, **kw):
        if cmd.startswith("pm list packages"): return "package:com.foo.retro\npackage:org.emu.test\npackage:com.bar.notes\npackage:com.baz.emu\n"
        if cmd == "dumpsys package org.emu.test": return SAMPLE_DUMPSYS
        if cmd == "dumpsys package com.foo.retro": return launcher_only
        if cmd == "dumpsys package com.baz.emu": return firebase_only
        return ""
    real_sh = globals()["sh"]
    globals()["sh"] = fake3
    try:
        buf = io.StringIO()
        with contextlib.redirect_stdout(buf), contextlib.redirect_stderr(io.StringIO()):
            cmd_survey(argparse.Namespace(all=False, repo="/tidak/ada"))
    finally:
        globals()["sh"] = real_sh
    out = buf.getvalue()
    assert "org.emu.test" in out and "com.foo.retro" in out and "HANYA LAUNCHER" in out, out
    assert "com.bar.notes" not in out    # bukan mirip emulator
    baz = [l for l in out.splitlines() if l.startswith("com.baz.emu")][0]
    assert "HANYA LAUNCHER" in baz and "DEEP LINK" not in baz, baz    # deep link login Firebase diabaikan
    clone = verdict("com.clone.psp", [dict(comp="com.clone.psp/org.ppsspp.ppsspp.PpssppActivity", view=True, launcher=False, default=True, schemes=["content", "file"],
                                             types=[], exts=["iso"], paths=[], deeplinks=[], hosts=[], other_actions=[])], {"org.ppsspp.ppsspp"})
    assert clone[1] == "VIEW file/content" and "klon" in clone[2], clone
    rx = log_filter("org.x.emu", "DolphinEmuNative")
    assert rx.search("F/libc    : Fatal signal 11 (SIGSEGV), code 1") and rx.search("I/DolphinEmuNative: Booting") and rx.search("E/ORG.X.EMU: x")
    assert not rx.search("I/ActivityTaskManager: Displayed other/.Main")
    print("selftest OK")

def main():
    ap = argparse.ArgumentParser(description="Selidiki emulator lewat adb")
    ap.add_argument("-s", dest="serial")
    ap.add_argument("--repo", default=".")
    ap.add_argument("--selftest", action="store_true")
    sub = ap.add_subparsers(dest="cmd")
    sub.add_parser("installed").set_defaults(fn=cmd_installed)
    p = sub.add_parser("probe"); p.add_argument("package"); p.set_defaults(fn=cmd_probe)
    p = sub.add_parser("survey"); p.add_argument("--all", action="store_true", help="periksa semua app pihak ketiga, bukan hanya yang mirip emulator"); p.set_defaults(fn=cmd_survey)
    p = sub.add_parser("who"); p.add_argument("what", help="ekstensi (gba) atau MIME (application/x-iso9660-image)"); p.set_defaults(fn=cmd_who)
    p = sub.add_parser("launch"); p.set_defaults(fn=cmd_launch)
    p.add_argument("component", help="paket/activity, mis. org.ppsspp.ppsspp/.PpssppActivity")
    p.add_argument("--action", default="android.intent.action.VIEW")
    p.add_argument("--rom", help="path ROM di perangkat; mengisi data file:// dan MIME */*")
    p.add_argument("--data"); p.add_argument("--mime")
    p.add_argument("--es", action="append", metavar="K=V"); p.add_argument("--ez", action="append", metavar="K=true"); p.add_argument("--ei", action="append", metavar="K=1")
    p.add_argument("--clear-task", action="store_true"); p.add_argument("--wait", type=float, default=3.0); p.add_argument("--dry-run", action="store_true")
    p.add_argument("--alive", type=float, default=5.0, help="tunggu lagi sekian detik lalu cek proses masih hidup (0 = lewati)")
    p.add_argument("--shot", metavar="BERKAS.png", help="simpan foto layar setelah --wait")
    p.add_argument("--level", default="W", choices=list("VDIWEF"), help="tingkat logcat terendah (V = semua)")
    p.add_argument("--log", metavar="REGEX", help="tambahan pola baris logcat yang ditampilkan (mis. DolphinEmuNative)")
    p.add_argument("--lines", type=int, default=25, help="jumlah baris log terakhir yang ditampilkan")
    sub.add_parser("known").set_defaults(fn=cmd_known)
    a = ap.parse_args()
    if a.selftest:
        return selftest()
    if not a.cmd:
        ap.print_help(); return
    if a.serial:
        ADB[:] = ["adb", "-s", a.serial]
    if a.cmd != "known" and not (a.cmd == "launch" and a.dry_run):
        devs = [l for l in adb("devices").splitlines()[1:] if l.strip().endswith("device")]
        if not devs:
            sys.exit("Tidak ada perangkat adb (cek kabel, USB debugging, dan `adb devices`).")
        if len(devs) > 1 and not a.serial:
            sys.exit("Lebih dari satu perangkat; pakai -s SERIAL.")
    a.fn(a)

main()
