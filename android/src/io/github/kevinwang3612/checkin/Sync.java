package io.github.kevinwang3612.checkin;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 跟網站共用同一個 GitHub Gist。權杖只會送到 api.github.com。 */
final class Sync {
  private Sync() {}
  static final String API = "https://api.github.com";
  static final String FILE = "eng30-progress.json";
  static final int MAX = 12 * 1024 * 1024;

  static final class Http extends IOException { final int code; Http(int code) { super("HTTP " + code); this.code = code; } }

  static String call(String method, String url, String token, String body) throws IOException {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    try {
      h.setRequestMethod(method); h.setConnectTimeout(15000); h.setReadTimeout(20000);
      h.setInstanceFollowRedirects(false); h.setUseCaches(false);
      h.setRequestProperty("Accept", "application/vnd.github+json"); h.setRequestProperty("User-Agent", "checkin-widget");
      if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
      if (body != null) {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/json"); h.setFixedLengthStreamingMode(b.length);
        h.getOutputStream().write(b);
      }
      int code = h.getResponseCode();
      if (code < 200 || code > 299) throw new Http(code);
      try (InputStream in = h.getInputStream()) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0;) { out.write(buf, 0, n); if (out.size() > MAX) throw new IOException("too large"); }
        return out.toString("UTF-8");
      }
    } finally { h.disconnect(); }
  }

  /** 用權杖找出網站建立的 Gist；找不到回傳 null（不會自己建立）。 */
  static String find(String token) throws IOException, JSONException {
    JSONArray a = new JSONArray(call("GET", API + "/gists?per_page=100", token, null));
    for (int i = 0; i < a.length(); i++) if (Core.obj(a.getJSONObject(i), "files").has(FILE)) return a.getJSONObject(i).getString("id");
    return null;
  }

  /** 同步一次。回傳 true 代表暫時失敗，稍後該再試。 */
  static synchronized boolean run(Context c) {
    if (!Store.connected(c)) return false;
    try {
      String token = Store.token(c), gist = Store.prefs(c).getString("gist", "");
      if (token == null) { Store.status(c, "權杖讀不到了，請重新連線"); return false; }
      if (!gist.matches("[0-9a-zA-Z]{8,64}")) { Store.status(c, "Gist 編號不正確，請重新連線"); return false; }
      JSONObject f = Core.obj(new JSONObject(call("GET", API + "/gists/" + gist, token, null)), "files").optJSONObject(FILE);
      if (f == null) { Store.status(c, "雲端還沒有進度，請先在網站連線同步"); return false; }
      String text = f.optString("content");
      if (f.optBoolean("truncated")) {
        String raw = f.optString("raw_url");
        if (!raw.startsWith("https://gist.githubusercontent.com/")) throw new JSONException("raw_url");
        text = call("GET", raw, null, null);
      }
      JSONObject remote = new JSONObject(text);   // 讀不懂就會丟出例外，絕不覆蓋雲端
      boolean push;
      synchronized (Store.class) {
        JSONObject log = Store.log(c);
        push = Core.merge(log, remote, LocalDate.now());
        Store.saveLog(c, log);
      }
      if (push) call("PATCH", API + "/gists/" + gist, token,
          new JSONObject().put("files", new JSONObject().put(FILE, new JSONObject().put("content", remote.toString()))).toString());
      Store.status(c, "已同步・" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
      return false;
    } catch (Http e) {
      Store.status(c, explain(e.code));
      return e.code >= 500 || e.code == 429;
    } catch (IOException e) {
      Store.status(c, "沒有網路，連上後會自動補傳");
      return true;
    } catch (JSONException e) {
      Store.status(c, "雲端資料看不懂，先不覆蓋它");
      return false;
    }
  }
  static String explain(int code) {
    return code == 401 ? "權杖無效或過期，請重新連線" : code == 403 ? "GitHub 拒絕：權杖要勾選 gist 權限" : code == 404 ? "找不到 Gist，請重新連線" : "GitHub 暫時有問題（" + code + "）";
  }
}
