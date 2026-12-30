package io.github.kevinwang3612.checkin;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;
import org.json.JSONException;
import org.json.JSONObject;

/** 紀錄的計算與合併。格式和規則跟網站相同：habit[日期] = {ex, min, soak, cnt}，hmod["日期|欄位"] = 修改時間，較晚改的為準。 */
final class Core {
  private Core() {}
  static final String[] FIELDS = {"ex", "min", "soak", "cnt"};
  static final int KEEP_DAYS = 70;

  static JSONObject empty() {
    try { return new JSONObject().put("habit", new JSONObject()).put("hmod", new JSONObject()); } catch (JSONException e) { throw new IllegalStateException(e); }
  }
  static JSONObject obj(JSONObject o, String k) { JSONObject x = o == null ? null : o.optJSONObject(k); return x == null ? new JSONObject() : x; }

  static int minutes(JSONObject log, LocalDate d) { return clamp(obj(obj(log, "habit"), d.toString()).optInt("min", 0), 999); }
  static int soaks(JSONObject log, LocalDate d) {
    JSONObject r = obj(obj(log, "habit"), d.toString());
    return r.optBoolean("soak", false) ? Math.max(1, clamp(r.optInt("cnt", 1), 9)) : 0;
  }
  static LocalDate monday(LocalDate d) { return d.with(DayOfWeek.MONDAY); }
  static int week(JSONObject log, LocalDate mon, boolean ex) { int n = 0; for (int i = 0; i < 7; i++) n += ex ? minutes(log, mon.plusDays(i)) : soaks(log, mon.plusDays(i)); return n; }
  private static int clamp(int v, int max) { return Math.max(0, Math.min(max, v)); }

  /** 設定某天的分鐘數或次數；0 代表沒做。 */
  static void set(JSONObject log, LocalDate d, boolean ex, int n, long now) throws JSONException {
    String id = d.toString(), num = ex ? "min" : "cnt", flag = ex ? "ex" : "soak";
    n = clamp(n, ex ? 999 : 9);
    put(log, id, num, n > 0 ? (Object) n : null);
    put(log, id, flag, n > 0 ? (Object) true : null);
    JSONObject mod = log.getJSONObject("hmod");
    for (String f : new String[] {num, flag}) mod.put(id + "|" + f, Math.max(now, mod.optLong(id + "|" + f) + 1));
  }

  private static void put(JSONObject state, String id, String f, Object v) throws JSONException {
    JSONObject habit = state.getJSONObject("habit"), r = habit.optJSONObject(id);
    if (v != null) { if (r == null) habit.put(id, r = new JSONObject()); r.put(f, v); }
    else if (r != null) { r.remove(f); if (r.length() == 0) habit.remove(id); }
  }
  private static Object get(JSONObject state, String id, String f) {
    JSONObject r = obj(obj(state, "habit"), id);
    if (f.equals("ex") || f.equals("soak")) return r.optBoolean(f, false) ? true : null;
    int n = clamp(r.optInt(f, 0), f.equals("min") ? 999 : 9);
    return n > 0 ? (Object) n : null;
  }
  private static LocalDate date(String s) {
    if (s.length() != 10) return null;
    try { return LocalDate.parse(s); } catch (RuntimeException e) { return null; }
  }

  /** 把手機的紀錄和雲端的完整進度互相合併。只碰運動、泡腳四個欄位，其他資料原封不動。回傳雲端是否需要更新。 */
  static boolean merge(JSONObject local, JSONObject remote, LocalDate today) throws JSONException {
    for (String k : new String[] {"habit", "hmod"}) {
      if (remote.has(k) && remote.optJSONObject(k) == null) throw new JSONException("bad " + k);
      if (!remote.has(k)) remote.put(k, new JSONObject());
    }
    LocalDate oldest = today.minusDays(KEEP_DAYS);
    TreeSet<String> ids = new TreeSet<>();
    for (JSONObject s : new JSONObject[] {local, remote}) {
      for (Iterator<String> it = s.getJSONObject("habit").keys(); it.hasNext();) ids.add(it.next());
      for (Iterator<String> it = s.getJSONObject("hmod").keys(); it.hasNext();) ids.add(it.next().split("\\|", 2)[0]);
    }
    boolean changed = false;
    JSONObject lm = local.getJSONObject("hmod"), rm = remote.getJSONObject("hmod");
    for (String id : ids) {
      LocalDate d = date(id);
      if (d == null || d.isBefore(oldest)) continue;
      for (String f : FIELDS) {
        String key = id + "|" + f;
        long a = lm.optLong(key), b = rm.optLong(key);
        Object va = get(local, id, f), vb = get(remote, id, f), v = a == b ? (va != null ? va : vb) : a > b ? va : vb;
        long t = Math.max(a, b);
        if (!same(v, va)) put(local, id, f, v);
        if (!same(v, vb)) { put(remote, id, f, v); changed = true; }
        if (t > a) lm.put(key, t);
        if (t > b) { rm.put(key, t); changed = true; }
      }
    }
    prune(local, oldest);
    return changed;
  }
  private static boolean same(Object a, Object b) { return a == null ? b == null : a.equals(b); }

  static void prune(JSONObject local, LocalDate oldest) throws JSONException {
    for (String part : new String[] {"habit", "hmod"}) {
      JSONObject o = local.getJSONObject(part);
      List<String> drop = new ArrayList<>();
      for (Iterator<String> it = o.keys(); it.hasNext();) { String k = it.next(); LocalDate d = date(k.split("\\|", 2)[0]); if (d == null || d.isBefore(oldest)) drop.add(k); }
      for (String k : drop) o.remove(k);
    }
  }
}
