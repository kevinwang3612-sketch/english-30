package io.github.kevinwang3612.checkin;
import java.time.LocalDate;
import org.json.JSONObject;
public class CoreTest {
  static void eq(Object a, Object b, String m) { if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(m + ": " + a + " != " + b); System.out.println("ok " + m); }
  public static void main(String[] x) throws Exception {
    LocalDate t = LocalDate.parse("2026-12-30"); String T = t.toString();
    JSONObject l = Core.empty(); Core.set(l, t, true, 15, 1000); Core.set(l, t, false, 1, 1000);
    JSONObject r = new JSONObject("{\"day\":3,\"food\":{\"a\":[1.5]},\"habit\":{\"2026-12-30\":{\"eng\":true,\"todo\":{\"mop\":true}},\"2026-12-23\":{\"ex\":true,\"min\":40},\"2026-12-22\":{\"soak\":true},\"2020-01-01\":{\"ex\":true}},\"hmod\":{\"2026-12-30|eng\":5}}");
    eq(Core.merge(l, r, t), true, "needs push");
    JSONObject d = r.getJSONObject("habit").getJSONObject(T);
    eq(d.getInt("min") + "," + d.getInt("cnt") + "," + d.getBoolean("eng") + "," + d.getJSONObject("todo"), "15,1,true,{\"mop\":true}", "other fields kept");
    eq(r.getInt("day") + r.getJSONObject("food").toString(), "3{\"a\":[1.5]}", "rest of state kept");
    eq(r.getJSONObject("habit").has("2020-01-01"), true, "old remote kept"); eq(l.getJSONObject("habit").has("2020-01-01"), false, "old not stored locally");
    eq(Core.week(l, Core.monday(t).minusDays(7), true), 40, "last week"); eq(Core.week(l, Core.monday(t).minusDays(7), false), 1, "legacy soak = 1");
    eq(Core.merge(l, r, t), false, "stable: nothing to push");
    Core.set(r, t, true, 0, 2000); eq(Core.merge(l, r, t), false, "newer remote reset wins"); eq(Core.minutes(l, t), 0, "reset applied"); eq(r.getJSONObject("habit").getJSONObject(T).has("ex"), false, "flag cleared");
    Core.set(l, t, true, 20, 1500); eq(Core.merge(l, r, t), true, "edit after reset wins even with slow clock"); eq(Core.minutes(r, t), 20, "20");
    JSONObject bad = new JSONObject("{\"habit\":{\"x|y\":{\"min\":5},\"2026-12-29\":{\"min\":\"abc\",\"ex\":\"no\",\"cnt\":-4}},\"hmod\":{\"2026-99-99|min\":9}}");
    Core.merge(l, bad, t); eq(Core.minutes(l, t.minusDays(1)), 0, "bad values ignored"); eq(l.getJSONObject("habit").has("x|y"), false, "bad date ignored");
    try { Core.merge(l, new JSONObject("{\"habit\":[]}"), t); throw new AssertionError("must refuse"); } catch (org.json.JSONException e) { System.out.println("ok refuses broken cloud data"); }
  }
}
