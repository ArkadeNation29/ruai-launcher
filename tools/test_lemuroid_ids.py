import sys, unittest, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).parent))
import lemuroid_ids as L

SAMPLE = """\
Shortcut service state
  User 0:
    Package: com.swordfish.lemuroid, UID: 10234
      Shortcuts:
        ShortcutInfo {id=6, flags=0x800 [ Pin], packageName=com.swordfish.lemuroid, activity=ComponentInfo{com.swordfish.lemuroid/.app.mobile.feature.main.MainActivity}, shortLabel=Super Mario Bros., resId=0, longLabel=null, resId=0, disabledMessage=null, resId=0, categories=null, icon=Icon(typ=ADAPTIVE_BITMAP size=216x216), rank=0, timestamp=1730000000000, intents=[Intent { act=android.intent.action.VIEW dat=lemuroid://com.swordfish.lemuroid/play-game/id/6 flg=0x10000000 }]}
        ShortcutInfo {id=1042, flags=0x800 [ Pin], packageName=com.swordfish.lemuroid, activity=null, shortLabel=Tom, Jerry & Spike (USA), resId=0, longLabel=null, resId=0, disabledMessage=null, icon=null, rank=0, intents=[Intent { dat=lemuroid://com.swordfish.lemuroid/play-game/id/1042 }]}
        ShortcutInfo {id=abc, flags=0x1, packageName=com.swordfish.lemuroid, shortLabel=Pakai Deep Link, resId=0, intents=[Intent { dat=lemuroid://com.swordfish.lemuroid/play-game/id/77 }]}
        ShortcutInfo {id=zzz, flags=0x1, packageName=com.swordfish.lemuroid, shortLabel=Tanpa Id Angka, resId=0, intents=[Intent { act=MAIN }]}
        ShortcutInfo {id=9, flags=0x1, packageName=com.other.app, shortLabel=Bukan Lemuroid, resId=0}
        ShortcutInfo {id=5, packageName=com.swordfish.lemuroid, shortLabel=null, resId=0, longLabel=Hanya Label Panjang, resId=0}
        ShortcutInfo {id=8, packageName=com.swordfish.lemuroid, shortLabel=A|B\tC, resId=0}
"""

REAL = """\
        Shortcuts:
          ShortcutInfo {id=game_26, flags=0x8a [PinIc-fStr]
            packageName=com.swordfish.lemuroid
            activity=ComponentInfo{com.swordfish.lemuroid/com.swordfish.lemuroid.app.mobile.feature.main.MainActivity}
            shortLabel=Machine, The (World) (GB Compatible) (Aftermarket) (Unl), resId=0[null]
            longLabel=Machine, The (World) (GB Compatible) (Aftermarket) (Unl), resId=0[null]
            disabledMessage=null, resId=0[null]
            disabledReason=[Not disabled]
            categories=null
            persons=null
            icon=null
            rank=0, timestamp=1793421795913
            intents=[Intent { act=android.intent.action.VIEW dat=lemuroid://com.swordfish.lemuroid/... }/null]
            extras=null
            iconRes=0[null], bitmapPath=/data/system_ce/0/shortcut_service/bitmaps/com.swordfish.lemuroid/1793421795912.png, iconUri=null}
            bitmap size=1238
          ShortcutInfo {id=game_24, flags=0x8a [PinIc-fStr]
            packageName=com.swordfish.lemuroid
            activity=ComponentInfo{com.swordfish.lemuroid/com.swordfish.lemuroid.app.mobile.feature.main.MainActivity}
            shortLabel=Duke Nukem (USA) (En,Fr,De,Es,It), resId=0[null]
            longLabel=Duke Nukem (USA) (En,Fr,De,Es,It), resId=0[null]
            intents=[Intent { act=android.intent.action.VIEW dat=lemuroid://com.swordfish.lemuroid/... }/null]
            bitmap size=131179
          ShortcutInfo {id=game_18, flags=0x8a [PinIc-fStr]
            packageName=com.swordfish.lemuroid
            shortLabel=Kirby's Dream Land (USA, Europe), resId=0[null]
            longLabel=Kirby's Dream Land (USA, Europe), resId=0[null]
            rank=0, timestamp=1793421774662
          ShortcutInfo {id=lain_1, flags=0x8a [PinIc-fStr]
            packageName=com.android.chrome
            shortLabel=Bukan Lemuroid, resId=0[null]
          ShortcutInfo {id=dyn_x, flags=0x1
            packageName=com.swordfish.lemuroid
            shortLabel=Bukan Game Id Angka, resId=0[null]
"""

class T(unittest.TestCase):
    def test_format_asli_hp_nat(self):
        r = L.parse_dumpsys(REAL)
        self.assertEqual(r, {"26": "Machine, The (World) (GB Compatible) (Aftermarket) (Unl)", "24": "Duke Nukem (USA) (En,Fr,De,Es,It)", "18": "Kirby's Dream Land (USA, Europe)"})

    def test_parse(self):
        r = L.parse_dumpsys(SAMPLE)
        self.assertEqual(r["6"], "Super Mario Bros.")
        self.assertEqual(r["1042"], "Tom, Jerry & Spike (USA)")       # koma di label tidak memotong
        self.assertEqual(r["77"], "Pakai Deep Link")                   # id bukan angka -> dari deep link
        self.assertNotIn("zzz", r); self.assertNotIn("9", r)
        self.assertEqual(r["5"], "Hanya Label Panjang")
        self.assertIn("A / B", r["8"])
        self.assertEqual(len(r), 5)

    def test_ids_file(self):
        t = "6|Mario\n\n x|bad\n7|\n8|Zelda|Link\nabc|no\n"
        self.assertEqual(L.parse_ids_file(t), {"6": "Mario", "8": "Zelda|Link"})

    def test_merge_tidak_menghapus(self):
        res, new, ch = L.merge({"1": "Lama", "2": "Dua"}, {"2": "Dua Baru", "3": "Tiga"})
        self.assertEqual(res, {"1": "Lama", "2": "Dua", "3": "Tiga"}); self.assertEqual(new, ["3"]); self.assertEqual(ch, [])
        res, new, ch = L.merge({"2": "Dua"}, {"2": "Dua Baru"}, refresh_labels=True)
        self.assertEqual(res["2"], "Dua Baru"); self.assertEqual(ch, [("2", "Dua", "Dua Baru")])

    def test_render_urut_dan_bolak_balik(self):
        ids = {"10": "b game", "2": "A game", "3": "a game"}
        txt = L.render(ids)
        self.assertEqual(txt.splitlines(), ["2|A game", "3|a game", "10|b game"])
        self.assertEqual(L.parse_ids_file(txt), ids)

    def test_label_aneh(self):
        self.assertEqual(L.clean_label("a|b"), "a / b")

if __name__ == "__main__": unittest.main()
