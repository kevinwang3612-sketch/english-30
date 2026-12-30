# 在虛擬手機上實際操作：打卡、連線、同步、斷網補傳、主畫面小工具。GitHub 用假的伺服器代替。
import json, os, re, subprocess, sys, threading, time, datetime
from http.server import BaseHTTPRequestHandler, HTTPServer
import xml.etree.ElementTree as ET
OUT = sys.argv[1]; TOKEN = "ghp_faketoken123456"; ID = "abcdef1234567890abcd"; FILE = "eng30-progress.json"
today = datetime.date.fromisoformat(subprocess.check_output(["adb", "shell", "date", "+%F"], text=True).strip()); T = str(today); LW = str(today - datetime.timedelta(days=7))
state = {"day": 5, "scores": {"1-1": {"att": 2}}, "food": {T: [{"n": "蛋"}]}, "habit": {LW: {"ex": True, "min": 40, "eng": True}}, "hmod": {}}
patches = []; bad = []
class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, code, o):
        b = json.dumps(o).encode(); self.send_response(code); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def ok(self):
        if self.headers.get("Authorization") == "Bearer " + TOKEN: return True
        self.send(401, {}); return False
    def do_GET(self):
        if not self.ok(): return
        if self.path.startswith("/gists?"): self.send(200, [{"id": "ffffffffffff", "files": {"x.txt": {}}}, {"id": ID, "files": {FILE: {}}}])
        elif self.path == "/gists/" + ID: self.send(200, {"files": {FILE: {"content": json.dumps(state), "truncated": False}}})
        else: self.send(404, {})
    def do_PATCH(self):
        global state
        if not self.ok(): return
        state = json.loads(json.loads(self.rfile.read(int(self.headers["Content-Length"])))["files"][FILE]["content"]); patches.append(1); self.send(200, {})
threading.Thread(target=HTTPServer(("127.0.0.1", 8000), H).serve_forever, daemon=True).start()
def sh(*a): return subprocess.run(["adb", "shell", *a], capture_output=True, text=True, timeout=60).stdout
def shot(n): open(f"{OUT}/{n}.png", "wb").write(subprocess.check_output(["adb", "exec-out", "screencap", "-p"]))
def nodes():
    for _ in range(5):
        sh("uiautomator", "dump", "/sdcard/u.xml"); x = sh("cat", "/sdcard/u.xml")
        try: return list(ET.fromstring(x[x.index("<?xml"):].encode()).iter("node"))
        except Exception: time.sleep(1)
    return []
def tap(text, last=False, tries=6):
    for i in range(tries):
        f = [n for n in nodes() if re.fullmatch(text, n.get("text") or "") or re.fullmatch(text, n.get("content-desc") or "")]
        if f:
            a, b, c, d = map(int, re.findall(r"\d+", f[-1 if last else 0].get("bounds"))); sh("input", "tap", str((a + c) // 2), str((b + d) // 2)); time.sleep(1.2); return
        if i > 1: sh("input", "swipe", "500", "1500", "500", "900", "300")
        time.sleep(1)
    shot("fail"); raise SystemExit("找不到：" + text + "\n" + str([n.get("text") for n in nodes() if n.get("text")]))
def wait(f, what, sec=60):
    e = time.time() + sec
    while time.time() < e:
        if f(): print("ok", what, flush=True); return
        time.sleep(1)
    shot("fail"); print(json.dumps(state, ensure_ascii=False)); print(sh("logcat", "-d", "-t", "150", "*:W")); raise SystemExit("失敗：" + what)
rec = lambda: state["habit"].get(T, {})
def main(): sh("am", "start", "-W", "-n", "io.github.kevinwang3612.checkin/.MainActivity"); time.sleep(2)
def see(t): return any(re.search(t, n.get("text") or "") for n in nodes())
main(); shot("1-main")
tap("泡腳加一次"); wait(lambda: see(r"泡腳 1/2 次"), "泡腳 +1")
tap("記錄運動分鐘數"); shot("2-dialog"); tap(r"\+15"); wait(lambda: see(r"^15 分$"), "運動 +15")
tap("貼上 GitHub 權杖.*", tries=8) if not see("ghp_") else None
tap("ghp_…"); sh("input", "text", TOKEN); sh("input", "keyevent", "111"); time.sleep(1); tap("連線")
wait(lambda: rec().get("min") == 15 and rec().get("cnt") == 1 and rec().get("ex") is True and rec().get("soak") is True, "連線後上傳到雲端")
assert state["food"] == {T: [{"n": "蛋"}]} and state["scores"] == {"1-1": {"att": 2}} and state["day"] == 5 and state["habit"][LW]["eng"] is True, "網站其他資料被改到了"; print("ok 網站其他資料原封不動")
time.sleep(2); shot("3-synced"); prefs = sh("run-as", "io.github.kevinwang3612.checkin", "cat", "shared_prefs/checkin.xml") or subprocess.run(["adb", "shell", "su", "0", "cat", "/data/data/io.github.kevinwang3612.checkin/shared_prefs/checkin.xml"], capture_output=True, text=True).stdout
assert "gist" in prefs and TOKEN not in prefs, "權杖沒有加密"; print("ok 權杖有加密")
now = int(time.time() * 1000) + 60000; state["habit"][T].update(min=45); state["hmod"].update({T + "|min": now, T + "|ex": now})
main(); [sh("input", "swipe", "500", "700", "500", "2000", "200") for _ in range(3)]
tap("立即更新"); wait(lambda: see(r"^45 分$"), "網站改的數字會傳到小工具"); wait(lambda: see(r"比上週多 5 分"), "跟上週比較"); shot("4-from-web")
tap("復原上一筆"); wait(lambda: rec().get("min") == 30, "復原也會同步")
tap("加到主畫面"); time.sleep(3); shot("5-pin"); tap(r"(?i)add to home screen|add automatically|add widget|add|加到主畫面.*|新增.*", last=True); time.sleep(3)
sh("input", "keyevent", "3"); time.sleep(4); shot("6-home")
if see(r"^30 分$"):
    before = rec().get("cnt"); tap("泡腳加一次"); wait(lambda: rec().get("cnt") == before + 1, "主畫面小工具直接打卡並同步")
    sh("svc", "wifi", "disable"); sh("svc", "data", "disable"); time.sleep(5); n = len(patches)
    tap("泡腳加一次"); tap("記錄運動分鐘數"); tap(r"\+5"); wait(lambda: see(r"^35 分$"), "沒網路也能打卡"); time.sleep(6); assert len(patches) == n; shot("7-offline")
    sh("svc", "wifi", "enable"); sh("svc", "data", "enable"); wait(lambda: rec().get("min") == 35 and rec().get("cnt") == before + 2, "恢復網路後自動補傳", 150)
    sh("cmd", "uimode", "night", "yes"); time.sleep(4); shot("8-night")
else: print("注意：主畫面上沒看到小工具", [n.get("text") for n in nodes() if n.get("text")]); raise SystemExit(1)
main(); shot("9-main-night"); sh("cmd", "uimode", "night", "no")
crash = sh("logcat", "-d", "-b", "crash"); assert "checkin" not in crash, crash; print("ok 沒有當機\n全部通過")
