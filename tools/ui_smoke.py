#!/usr/bin/env python3
"""Uji asap UI lewat adb + uiautomator (tanpa menyentuh layar manual).

Pakai (dari root proyek, HP tersambung, layar menyala dan tidak terkunci, app terpasang):
    python3 tools/ui_smoke.py                 # semua uji
    python3 tools/ui_smoke.py --only menu,pager
    python3 tools/ui_smoke.py --selftest      # uji pengurai tanpa perangkat
Label teks diambil dari app/src/main/res/values*/strings.xml (EN dan ID), jadi bahasa HP tidak masalah.
Uji: launch, menu (sandwich), filter (multi-pilih platform + tag + hapus), pager (geser + tombol mengambang),
     pencarian (pager mati, huruf q/e tidak tertelan), pintasan keyboard (E/Q, Ctrl+1/2).
Hasil: PASS / FAIL / SKIP per uji; kode keluar 1 bila ada FAIL. --dump-debug menyimpan dump terakhir ke ui_last.xml.
"""
import argparse, pathlib, re, subprocess, sys, time
import xml.etree.ElementTree as ET

PKG = "com.an29.ruai"
RES = pathlib.Path("app/src/main/res")
DEBUG = False
_last_xml = ""

# ---------- label dari strings.xml ----------
def load_labels(res=RES):
    out = {}
    for f in (res / "values" / "strings.xml", res / "values-in" / "strings.xml"):
        if not f.exists():
            continue
        for el in ET.parse(f).getroot():
            name = el.get("name")
            if el.tag == "string":
                vals = [el.text or ""]
            elif el.tag == "plurals":
                vals = [(i.text or "") for i in el]
            else:
                continue
            out.setdefault(name, []).extend(v.replace("\\'", "'").replace('\\"', '"') for v in vals)
    return out

_PH = re.compile(r"%(?:\d+\$)?([sd])")

def label_re(labels, key):
    alts = []
    for raw in labels[key]:
        parts, pos = [], 0
        for m in _PH.finditer(raw):
            parts.append(re.escape(raw[pos:m.start()]))
            parts.append(r"\d+" if m.group(1) == "d" else r".+?")
            pos = m.end()
        parts.append(re.escape(raw[pos:]))
        alts.append("".join(parts))
    return re.compile("^(?:" + "|".join(alts) + ")$", re.I | re.S)

# ---------- dump uiautomator ----------
class Node:
    def __init__(self, text, desc, bounds, clickable, cls):
        self.text, self.desc, self.bounds, self.clickable, self.cls = text, desc, bounds, clickable, cls
    @property
    def cx(self): return (self.bounds[0] + self.bounds[2]) // 2
    @property
    def cy(self): return (self.bounds[1] + self.bounds[3]) // 2
    def __repr__(self): return "Node(%r,%r,%s)" % (self.text, self.desc, self.bounds)

_B = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")

def parse_dump(xml_text, pkg=PKG):
    i = xml_text.find("<?xml")
    j = xml_text.rfind(">")  # akhir XML (juga untuk dump --windows yang berakar <displays>)
    if i < 0 or j < 0:
        return []
    root = ET.fromstring(xml_text[i:j + 1])
    nodes, wc = [], [0]
    def walk(el, click, win):  # clickable diwarisi dari induk; win = indeks <window> (0 bila dump biasa)
        for ch in el:
            if ch.tag == "window":
                wc[0] += 1
                walk(ch, click, wc[0])
            elif ch.tag == "node":
                c = click or ch.get("clickable") == "true"
                m = _B.fullmatch(ch.get("bounds", ""))
                if m and (not pkg or ch.get("package") == pkg):
                    nd = Node(ch.get("text", ""), ch.get("content-desc", ""), tuple(int(g) for g in m.groups()), c, ch.get("class", ""))
                    nd.win = win
                    nodes.append(nd)
                walk(ch, c, win)
            else:
                walk(ch, click, win)
    walk(root, False, 0)
    return nodes

def find_all(nodes, pat):
    return [n for n in nodes if (n.text and pat.match(n.text)) or (n.desc and pat.match(n.desc))]

def section_items(nodes, start_pat, stop_pats, skip_pats=()):
    """Item yang bisa diklik di antara label bagian [start_pat] dan label bagian berikutnya (atau akhir)."""
    starts = find_all(nodes, start_pat)
    if not starts:
        return []
    y0 = starts[0].cy
    stops = [n.cy for p in stop_pats for n in find_all(nodes, p) if n.cy > y0]
    y1 = min(stops) if stops else 10 ** 9
    items = [n for n in nodes if n.clickable and y0 < n.cy < y1 and n.text and getattr(n, "win", 0) == getattr(starts[0], "win", 0)
             and not any(p.match(n.text) for p in skip_pats)]
    return sorted(items, key=lambda n: n.cy)

# ---------- adb ----------
def adb(*args, timeout=30):
    r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)
    return r.stdout

def dump():
    global _last_xml
    for cmd in (["exec-out", "uiautomator", "dump", "--windows", "/dev/tty"], ["exec-out", "uiautomator", "dump", "/dev/tty"]):
        out = adb(*cmd)
        if "<hierarchy" in out:
            _last_xml = out
            if DEBUG:
                pathlib.Path("ui_last.xml").write_text(out, encoding="utf-8")
            try:
                return parse_dump(out)
            except ET.ParseError:
                continue  # coba perintah berikutnya (tanpa --windows)
    return []

def tap(n): adb("shell", "input", "tap", str(n.cx), str(n.cy)); time.sleep(0.5)
def key(code): adb("shell", "input", "keyevent", str(code)); time.sleep(0.6)
def swipe(x1, y1, x2, y2, ms=250): adb("shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), str(ms)); time.sleep(0.8)

def screen():
    m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
    return (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)

def wait_for(pat, timeout=8):
    t0 = time.time()
    while time.time() - t0 < timeout:
        hit = find_all(dump(), pat)
        if hit:
            return hit[0]
        time.sleep(0.6)
    return None

def gone(pat, timeout=4):
    t0 = time.time()
    while time.time() - t0 < timeout:
        if not find_all(dump(), pat):
            return True
        time.sleep(0.6)
    return False

class Skip(Exception): pass
class Fail(Exception): pass
def need(cond, msg):
    if not cond: raise Fail(msg)

def ensure_home(L):
    """Pastikan app di depan dan di Home: relaunch bila hilang, Back bila popup/halaman lain (Back di Home = keluar app, jadi hanya dipakai saat Home belum bersih)."""
    for _ in range(5):
        nodes = dump()
        if not nodes:
            adb("shell", "am", "start", "-n", PKG + "/dev.nat.hub.MainActivity"); time.sleep(2.5); continue
        if find_all(nodes, L["my_collection"]) and len({getattr(n, "win", 0) for n in nodes}) <= 1:
            return
        key(4)
    raise Fail("tidak bisa kembali ke Home sebelum uji")

def diag(name):
    try:
        pathlib.Path("ui_fail_%s.xml" % name).write_text(_last_xml, encoding="utf-8")
        focus = [l.strip() for l in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus" in l]
        print("   diag: fokus=%s; dump terakhir -> ui_fail_%s.xml" % (focus[:1], name))
    except Exception as e:
        print("   diag gagal: %r" % e)

# ---------- uji ----------
def pill_node(L):
    """Pill filter: node di baris yang sama dengan judul My Collection, di kanannya."""
    nodes = dump()
    title = find_all(nodes, L["my_collection"])
    if not title:
        return None
    t = title[0]
    cands = [n for n in nodes if n.text and abs(n.cy - t.cy) < 80 and n.cx > t.cx and not L["my_collection"].match(n.text)]
    return min(cands, key=lambda n: n.cx) if cands else None

def open_pill_menu(L):
    p = pill_node(L)
    need(p is not None, "pill filter tidak ditemukan di sebelah judul My Collection")
    tap(p)

def t_launch(L):
    adb("shell", "am", "force-stop", PKG); time.sleep(1)
    adb("shell", "am", "start", "-n", PKG + "/dev.nat.hub.MainActivity"); time.sleep(3)
    need(wait_for(L["my_collection"], 25), "layar Home (My Collection) tidak muncul dalam 25 dtk")

def t_menu(L):
    # F4: ikon menu diganti roda gigi yang membuka halaman Pengaturan (kolom cari + seksi); Back menutupnya
    btn = find_all(dump(), L["nav_settings"])
    need(btn, "ikon Pengaturan (roda gigi) tidak ditemukan")
    tap(btn[0])
    time.sleep(0.8)
    nodes = dump()
    need(find_all(nodes, L["settings_search_hint"]), "halaman Pengaturan tidak terbuka (kolom cari tidak terlihat)")
    need(find_all(nodes, L["detect_games"]), "baris Deteksi game tidak ada di Pengaturan")
    key(4)
    time.sleep(0.5)
    need(not find_all(dump(), L["settings_search_hint"]), "Pengaturan tidak menutup dengan Back")

def t_filter(L):
    open_pill_menu(L)
    nodes = dump()
    if not find_all(nodes, L["filter_section_platform"]) and not find_all(nodes, L["filter_section_tag"]):
        key(4)
        raise Skip("dropdown filter tidak terbaca atau tidak ada opsi")
    skip = [L["filter_clear"], L["filter_section_platform"], L["filter_section_tag"]]
    plats = section_items(nodes, L["filter_section_platform"], [L["filter_section_tag"]], skip)
    if len(plats) < 2:
        key(4)
        raise Skip("perlu minimal 2 platform di perpustakaan (ada %d)" % len(plats))
    tap(plats[0])
    need(find_all(dump(), L["filter_section_platform"]), "dropdown tertutup setelah memilih (harus tetap terbuka untuk multi-pilih)")
    tap(section_items(dump(), L["filter_section_platform"], [L["filter_section_tag"]], skip)[1])
    key(4)
    p = pill_node(L)
    need(p is not None and re.match(r"^2\b", p.text), "pill harus menampilkan 2 filter, tampil: %r" % (p.text if p else None))
    # tambah satu tag/status bila ada
    open_pill_menu(L)
    tags = section_items(dump(), L["filter_section_tag"], [], skip)
    if tags:
        tap(tags[0])
        key(4)
        p = pill_node(L)
        need(p is not None and re.match(r"^3\b", p.text), "pill harus menampilkan 3 filter, tampil: %r" % (p.text if p else None))
        open_pill_menu(L)
    clear = find_all(dump(), L["filter_clear"])
    need(clear, "item 'Hapus filter' tidak muncul saat ada filter aktif")
    tap(clear[0])
    p = pill_node(L)
    need(p is not None and L["filter_all"].match(p.text), "setelah hapus filter pill harus kembali ke Semua/All, tampil: %r" % (p.text if p else None))

def t_pager(L):
    w, h = screen()
    swipe(int(w * .85), h // 2, int(w * .15), h // 2)
    need(wait_for(L["dashboard_total_label"]), "geser kiri tidak membuka Dashboard")
    swipe(int(w * .15), h // 2, int(w * .85), h // 2)
    need(wait_for(L["my_collection"]), "geser kanan tidak kembali ke Home")
    dash = [n for n in find_all(dump(), L["nav_dashboard"]) if n.clickable]
    if not dash:
        raise Skip("tombol mengambang tidak ada (layar lebar memakai rail, atau dimatikan)")
    tap(dash[0])
    need(wait_for(L["dashboard_total_label"]), "tombol mengambang Dashboard tidak bekerja")
    home = [n for n in find_all(dump(), L["nav_home"]) if n.clickable]
    need(home, "tombol Home tidak ditemukan di Dashboard")
    tap(home[0])
    need(wait_for(L["my_collection"]), "tombol mengambang Home tidak bekerja")

def t_search(L):
    s = [n for n in find_all(dump(), L["action_search"]) if n.clickable]
    need(s, "ikon cari tidak ditemukan")
    tap(s[0])
    time.sleep(0.8)
    edit = [n for n in dump() if n.cls.endswith("EditText")]
    need(edit, "kolom pencarian tidak muncul")
    w, h = screen()
    swipe(int(w * .85), h // 2, int(w * .15), h // 2)
    need(not find_all(dump(), L["dashboard_total_label"]), "pager masih bisa digeser saat pencarian aktif (harus nonaktif)")
    adb("shell", "input", "text", "qe"); time.sleep(0.8)
    edit = [n for n in dump() if n.cls.endswith("EditText")]
    if not edit or not edit[0].text:
        key(4)
        raise Skip("kolom pencarian tidak menerima teks dari adb (fokus?)")
    need("q" in edit[0].text and "e" in edit[0].text, "huruf q/e tertelan pintasan saat mengetik: isi kolom %r" % edit[0].text)
    need(not find_all(dump(), L["dashboard_total_label"]), "Q/E memindahkan halaman saat mengetik")
    key(4); time.sleep(0.5)
    if [n for n in dump() if n.cls.endswith("EditText")]:
        key(4)
    need(wait_for(L["my_collection"]), "pencarian tidak menutup dengan Back")

def t_keys(L):
    key(33)  # E
    need(wait_for(L["dashboard_total_label"]), "tombol E tidak membuka Dashboard")
    key(45)  # Q
    need(wait_for(L["my_collection"]), "tombol Q tidak kembali ke Home")
    out = adb("shell", "input", "keycombination", "113", "9")   # Ctrl+2
    if "xception" in out or "nknown" in out or "rror" in out:
        raise Skip("perangkat tidak mendukung 'input keycombination' (Ctrl+1/2 tidak diuji)")
    need(wait_for(L["dashboard_total_label"]), "Ctrl+2 tidak membuka Dashboard")
    adb("shell", "input", "keycombination", "113", "8")         # Ctrl+1
    need(wait_for(L["my_collection"]), "Ctrl+1 tidak kembali ke Home")

TESTS = [("launch", t_launch), ("menu", t_menu), ("filter", t_filter), ("pager", t_pager), ("search", t_search), ("keys", t_keys)]

# ---------- selftest ----------
_FIX = """<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>
<hierarchy rotation="0">
 <node class="android.widget.FrameLayout" package="com.an29.ruai" text="" content-desc="" clickable="false" bounds="[0,0][1080,2400]">
  <node class="android.widget.TextView" package="com.an29.ruai" text="My Collection" content-desc="" clickable="false" bounds="[60,500][420,560]"/>
  <node class="android.view.View" package="com.an29.ruai" text="All" content-desc="" clickable="true" bounds="[460,490][620,570]"/>
  <node class="android.view.View" package="com.an29.ruai" text="Platform" content-desc="" clickable="false" bounds="[40,700][300,740]"/>
  <node class="android.view.View" package="com.an29.ruai" text="NES" content-desc="" clickable="true" bounds="[40,760][500,840]"/>
  <node class="android.view.View" package="com.an29.ruai" text="Game Boy" content-desc="" clickable="true" bounds="[40,850][500,930]"/>
  <node class="android.view.View" package="com.an29.ruai" text="Untagged" content-desc="" clickable="true" bounds="[40,940][500,1020]"/>
  <node class="android.view.View" package="com.an29.ruai" text="Tag" content-desc="" clickable="false" bounds="[40,1040][300,1080]"/>
  <node class="android.view.View" package="com.an29.ruai" text="Ongoing" content-desc="" clickable="true" bounds="[40,1100][500,1180]"/>
  <node class="android.widget.ImageView" package="com.an29.ruai" text="" content-desc="Menu" clickable="true" bounds="[900,100][980,180]"/>
 </node>
 <node class="android.widget.FrameLayout" package="com.other.app" text="Platform" content-desc="" clickable="true" bounds="[0,0][10,10]"/>
</hierarchy>
UI hierchary dumped to: /dev/tty"""

_FIXW = (_FIX.replace('<hierarchy rotation="0">', '<displays><display id="0"><window id="1"><hierarchy rotation="0">', 1)
         .replace("</hierarchy>", '</hierarchy></window><window id="2"><hierarchy rotation="0"><node class="android.widget.TextView" package="com.an29.ruai" text="Riwayat" content-desc="" clickable="true" bounds="[10,10][20,20]"/></hierarchy></window></display></displays>', 1))

def selftest():
    L = load_labels()
    ok = True
    def check(name, cond):
        nonlocal ok
        print(("PASS " if cond else "FAIL ") + name)
        ok = ok and cond
    nodes = parse_dump(_FIX)
    check("parse: 10 node milik com.an29.ruai (root + 9 elemen)", len(nodes) == 10)
    check("bounds & titik tengah", nodes[1].bounds == (60, 500, 420, 560) and (nodes[1].cx, nodes[1].cy) == (240, 530))
    check("label_re EN+ID: filter_all", bool(label_re(L, "filter_all").match("All")) and bool(label_re(L, "filter_all").match("semua")))
    check("label_re plural: filter_count", all(label_re(L, "filter_count").match(s) for s in ("2 filters", "3 filter", "1 filter")))
    check("label_re placeholder: today_played", bool(label_re(L, "today_played").match("Today Played: 5h 32m")) and bool(label_re(L, "today_played").match("Dimainkan hari ini: 1j 05m")))
    check("label_re apostrof & dash: toast_hidden/cover_none_found ada", "toast_hidden" in L and "cover_none_found" in L)
    LL = {k: label_re(L, k) for k in ("my_collection", "filter_section_platform", "filter_section_tag", "filter_clear", "filter_all", "action_menu")}
    check("find_all: judul dan ikon menu (content-desc)", len(find_all(nodes, LL["my_collection"])) == 1 and len(find_all(nodes, LL["action_menu"])) == 1)
    items = section_items(nodes, LL["filter_section_platform"], [LL["filter_section_tag"]], [LL["filter_clear"]])
    check("section_items: 3 item platform urut atas-bawah", [n.text for n in items] == ["NES", "Game Boy", "Untagged"])
    tags = section_items(nodes, LL["filter_section_tag"], [], [])
    check("section_items: tag terakhir sampai akhir", [n.text for n in tags] == ["Ongoing"])
    check("paket lain diabaikan", not any(n.bounds == (0, 0, 10, 10) for n in nodes))
    nw = parse_dump(_FIXW)
    check("parse --windows: akar <displays>, 2 window (11 node, popup terbaca)", len(nw) == 11 and any(n.text == "Riwayat" for n in nw))
    nc = parse_dump('<?xml version="1.0"?><hierarchy><node class="a" package="com.an29.ruai" text="" content-desc="" clickable="true" bounds="[0,0][100,100]"><node class="b" package="com.an29.ruai" text="" content-desc="Cari" clickable="false" bounds="[10,10][50,50]"/></node></hierarchy>')
    check("clickable diwarisi dari induk (anak Compose)", len(nc) == 2 and nc[1].clickable)
    check("window: tiap <window> dapat indeks sendiri", {getattr(n, "win", -1) for n in nw} == {1, 2} and {getattr(n, "win", -1) for n in nodes} == {0})
    check("parse: XML rusak -> daftar kosong", parse_dump("bukan xml") == [])
    print("selftest:", "OK" if ok else "ADA YANG GAGAL")
    return 0 if ok else 1

def main():
    global DEBUG
    ap = argparse.ArgumentParser()
    ap.add_argument("--only"); ap.add_argument("--selftest", action="store_true"); ap.add_argument("--dump-debug", action="store_true")
    a = ap.parse_args()
    if a.selftest:
        sys.exit(selftest())
    DEBUG = a.dump_debug
    if "device" not in adb("get-state"):
        sys.exit("tidak ada perangkat adb yang tersambung")
    labels = load_labels()
    L = {k: label_re(labels, k) for k in labels}
    only = set(a.only.split(",")) if a.only else None
    fails = 0
    for name, fn in TESTS:
        if only and name not in only:
            continue
        try:
            if name != "launch":
                ensure_home(L)
            fn(L); print("[PASS] " + name)
        except Skip as e:
            print("[SKIP] %s: %s" % (name, e))
        except Fail as e:
            fails += 1; print("[FAIL] %s: %s" % (name, e)); diag(name)
        except Exception as e:
            fails += 1; print("[FAIL] %s: galat tak terduga %r" % (name, e)); diag(name)
    print("selesai: %d gagal" % fails)
    sys.exit(1 if fails else 0)

main()
