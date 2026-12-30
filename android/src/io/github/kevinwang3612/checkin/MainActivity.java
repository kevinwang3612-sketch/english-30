package io.github.kevinwang3612.checkin;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;

/** 設定畫面：預覽、加到主畫面、同步、自訂名稱和目標。 */
public class MainActivity extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
  static final String REPO = "kevinwang3612-sketch/english-30";
  private FrameLayout preview;
  private LinearLayout sync, update;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    ScrollView sv = new ScrollView(this);
    LinearLayout box = Ui.column(this); int p = Ui.dp(this, 18); box.setPadding(p, p, p, p * 2); sv.addView(box);
    if (Build.VERSION.SDK_INT >= 30) sv.setOnApplyWindowInsetsListener((v, in) -> {
      android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()); v.setPadding(i.left, i.top, i.right, i.bottom); return WindowInsets.CONSUMED; });
    else sv.setFitsSystemWindows(true);
    setContentView(sv);

    head(box, "📱 打卡小工具");
    update = Ui.column(this); box.addView(update);
    preview = new FrameLayout(this); box.addView(preview, new LinearLayout.LayoutParams(-1, Ui.dp(this, 172)));
    box.addView(Ui.button(this, "加到主畫面", () -> {
      AppWidgetManager m = AppWidgetManager.getInstance(this);
      if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(this, Widget.class), null, null)) toast("請長按主畫面空白處 → 小工具 → 打卡小工具");
    }));
    box.addView(Ui.button(this, "打開打卡網站", () -> open(Widget.SITE)));

    head(box, "🔄 跟網站同步");
    sync = Ui.column(this); box.addView(sync);

    head(box, "⚙️ 自訂");
    SharedPreferences sp = Store.prefs(this);
    EditText ne = field(box, "第一顆按鈕（記分鐘）的名稱", Store.name(this, true), false), ns = field(box, "第二顆按鈕（記次數）的名稱", Store.name(this, false), false);
    EditText g = field(box, "第二顆按鈕每週目標幾次", String.valueOf(Store.goal(this)), true);
    CheckBox ce = check(box, "顯示第一顆按鈕", Store.show(this, true)), cs = check(box, "顯示第二顆按鈕", Store.show(this, false));
    box.addView(Ui.button(this, "儲存設定", () -> {
      int goal = 0; try { goal = Integer.parseInt(g.getText().toString().trim()); } catch (NumberFormatException e) { /* 下面會提醒 */ }
      if (goal < 1 || goal > 60) { g.setError("請輸入 1 到 60"); return; }
      if (!ce.isChecked() && !cs.isChecked()) { toast("至少要留一顆按鈕喔"); return; }
      sp.edit().putString("nameEx", ne.getText().toString().trim()).putString("nameSoak", ns.getText().toString().trim()).putInt("goal", goal)
          .putBoolean("showEx", ce.isChecked()).putBoolean("showSoak", cs.isChecked()).commit();
      Widget.refresh(this); toast("已儲存 👍");
    }));
    box.addView(Ui.text(this, "改名稱只影響小工具的顯示，網站上仍然記在「運動」和「泡腳」。", 13));
    box.addView(Ui.text(this, "版本 " + version(), 13));
    checkUpdate();
  }
  @Override protected void onResume() { super.onResume(); Store.prefs(this).registerOnSharedPreferenceChangeListener(this); draw(); drawSync(); SyncJob.soon(this); }
  @Override protected void onPause() { super.onPause(); Store.prefs(this).unregisterOnSharedPreferenceChangeListener(this); }
  @Override public void onSharedPreferenceChanged(SharedPreferences sp, String k) { runOnUiThread(() -> { draw(); if (k == null || k.equals("status") || k.equals("token")) drawSync(); }); }

  private void draw() { preview.removeAllViews(); preview.addView(Widget.views(this, true).apply(this, preview)); }

  private void drawSync() {
    sync.removeAllViews();
    if (Store.connected(this)) {
      sync.addView(Ui.text(this, "✅ 已連線　" + Store.prefs(this).getString("status", "等待第一次同步…"), 15));
      sync.addView(Ui.button(this, "立即同步", () -> SyncJob.soon(this)));
      sync.addView(Ui.button(this, "中斷連線（刪除權杖）", () -> { Store.disconnect(this); drawSync(); }));
      return;
    }
    sync.addView(Ui.text(this, "貼上 GitHub 權杖（只要勾 gist 權限），就會跟網站共用同一份紀錄。權杖會加密存在這台手機，只會送到 GitHub。不連線也能用，紀錄先存在手機裡。", 14));
    EditText t = new EditText(this); t.setHint("ghp_…"); t.setSingleLine(); t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); t.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO); sync.addView(t);
    TextView msg = Ui.text(this, "", 14);
    Button[] go = new Button[1];
    go[0] = Ui.button(this, "連線", () -> {
      String token = t.getText().toString().trim();
      if (!token.matches("[A-Za-z0-9_]{10,300}")) { msg.setText("這看起來不是 GitHub 權杖，請再貼一次"); return; }
      go[0].setEnabled(false); msg.setText("連線中…");
      new Thread(() -> {
        String err = null;
        try {
          String id = Sync.find(token);
          if (id == null) err = "找不到網站的進度。請先在網站「更多 → GitHub Gist 自動同步」連線一次，再回來這裡";
          else { Store.connect(this, token, id); Sync.run(getApplicationContext()); Widget.refresh(getApplicationContext()); }
        } catch (Sync.Http e) { err = Sync.explain(e.code); } catch (java.io.IOException e) { err = "連不上 GitHub，請檢查網路"; } catch (Exception e) { err = "連線失敗，請再試一次"; }
        String m = err;
        runOnUiThread(() -> { if (m == null) drawSync(); else { go[0].setEnabled(true); msg.setText(m); } });
      }).start();
    });
    sync.addView(go[0]); sync.addView(msg);
    sync.addView(Ui.button(this, "去 GitHub 產生權杖", () -> open("https://github.com/settings/tokens/new?scopes=gist&description=checkin-widget")));
  }

  private int version() { try { return (int) getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return 0; } }
  private void checkUpdate() {
    new Thread(() -> {
      try {
        String tag = new JSONObject(Sync.call("GET", "https://api.github.com/repos/" + REPO + "/releases/latest", null, null)).optString("tag_name");
        if (tag.matches("app-v\\d{1,8}") && Integer.parseInt(tag.substring(5)) > version()) runOnUiThread(() -> { if (update.getChildCount() == 0) update.addView(
            Ui.button(this, "🆕 有新版，點我下載", () -> open("https://github.com/" + REPO + "/releases/latest/download/checkin.apk"))); });
      } catch (Exception e) { /* 沒網路就下次再看 */ }
    }).start();
  }
  private void open(String url) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (RuntimeException e) { toast("找不到可以打開網頁的 App"); } }
  private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
  private void head(LinearLayout box, String s) { TextView t = Ui.text(this, s, 20); t.setTypeface(null, 1); t.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 6)); box.addView(t); }
  private EditText field(LinearLayout box, String label, String v, boolean num) {
    box.addView(Ui.text(this, label, 14)); EditText e = new EditText(this); e.setText(v); e.setSingleLine(); e.setContentDescription(label);
    e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(num ? 2 : 6)}); if (num) e.setInputType(InputType.TYPE_CLASS_NUMBER); box.addView(e); return e;
  }
  private CheckBox check(LinearLayout box, String s, boolean on) { CheckBox c = new CheckBox(this); c.setText(s); c.setChecked(on); box.addView(c); return c; }
}
