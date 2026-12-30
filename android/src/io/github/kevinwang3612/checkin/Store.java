package io.github.kevinwang3612.checkin;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.LocalDate;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONException;
import org.json.JSONObject;

/** 手機裡的資料：打卡紀錄、設定、加密過的權杖。 */
final class Store {
  private Store() {}
  static SharedPreferences prefs(Context c) { return c.getSharedPreferences("checkin", Context.MODE_PRIVATE); }

  static synchronized JSONObject log(Context c) {
    try {
      JSONObject o = new JSONObject(prefs(c).getString("log", ""));
      if (o.optJSONObject("habit") != null && o.optJSONObject("hmod") != null) return o;
    } catch (JSONException e) { /* 第一次使用 */ }
    return Core.empty();
  }
  static synchronized void saveLog(Context c, JSONObject log) { prefs(c).edit().putString("log", log.toString()).commit(); }

  /** 加分鐘或加次數，並記下這一筆讓「復原」使用。回傳實際加了多少。 */
  static synchronized int add(Context c, boolean ex, int by) {
    try {
      JSONObject log = log(c); LocalDate d = LocalDate.now();
      int before = ex ? Core.minutes(log, d) : Core.soaks(log, d);
      Core.set(log, d, ex, before + by, System.currentTimeMillis());
      int did = (ex ? Core.minutes(log, d) : Core.soaks(log, d)) - before;
      saveLog(c, log);
      if (did > 0) prefs(c).edit().putString("last", new JSONObject().put("d", d.toString()).put("ex", ex).put("by", did).toString()).commit();
      return did;
    } catch (JSONException e) { return 0; }
  }
  static boolean canUndo(Context c) { return prefs(c).contains("last"); }
  static synchronized boolean undo(Context c) {
    try {
      JSONObject l = new JSONObject(prefs(c).getString("last", "")), log = log(c);
      LocalDate d = LocalDate.parse(l.getString("d")); boolean ex = l.getBoolean("ex");
      Core.set(log, d, ex, (ex ? Core.minutes(log, d) : Core.soaks(log, d)) - l.getInt("by"), System.currentTimeMillis());
      saveLog(c, log); prefs(c).edit().remove("last").commit();
      return true;
    } catch (JSONException | RuntimeException e) { return false; }
  }

  static String name(Context c, boolean ex) { String s = prefs(c).getString(ex ? "nameEx" : "nameSoak", ""); return s.isEmpty() ? (ex ? "運動" : "泡腳") : s; }
  static boolean show(Context c, boolean ex) { return prefs(c).getBoolean(ex ? "showEx" : "showSoak", true); }
  static int goal(Context c) { return prefs(c).getInt("goal", 2); }

  // 權杖用手機的安全晶片（Android Keystore）加密後才存
  private static SecretKey key() throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
    if (ks.getKey("sync", null) instanceof SecretKey) return (SecretKey) ks.getKey("sync", null);
    KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
    g.init(new KeyGenParameterSpec.Builder("sync", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
    return g.generateKey();
  }
  static void connect(Context c, String token, String gist) throws Exception {
    Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(Cipher.ENCRYPT_MODE, key());
    String v = Base64.encodeToString(x.getIV(), Base64.NO_WRAP) + ":" + Base64.encodeToString(x.doFinal(token.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    prefs(c).edit().putString("token", v).putString("gist", gist).commit();
  }
  static String token(Context c) {
    try {
      String[] p = prefs(c).getString("token", "").split(":");
      Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
      return new String(x.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
    } catch (Exception e) { return null; }
  }
  static boolean connected(Context c) { return prefs(c).contains("token") && prefs(c).contains("gist"); }
  static void disconnect(Context c) { prefs(c).edit().remove("token").remove("gist").remove("status").commit(); }
  static void status(Context c, String s) { prefs(c).edit().putString("status", s).commit(); }
}
