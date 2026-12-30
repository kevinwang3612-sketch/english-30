package io.github.kevinwang3612.checkin;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** 按小工具「運動」跳出來的小視窗：選幾分鐘。 */
public class LogActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    int p = Ui.dp(this, 20);
    LinearLayout box = Ui.column(this); box.setPadding(p, p, p, p);
    TextView t = Ui.text(this, "這次" + Store.name(this, true) + "幾分鐘？", 19); t.setTypeface(null, 1); box.addView(t);
    int[][] rows = {{2, 5, 10}, {15, 20, 30}};
    for (int[] r : rows) {
      LinearLayout row = new LinearLayout(this);
      for (int n : r) { Button x = Ui.button(this, "+" + n, () -> add(n)); row.addView(x, new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1)); }
      box.addView(row);
    }
    LinearLayout row = new LinearLayout(this);
    EditText in = new EditText(this); in.setHint("自己填"); in.setInputType(InputType.TYPE_CLASS_NUMBER); in.setSingleLine();
    Runnable go = () -> { int n = 0; try { n = Integer.parseInt(in.getText().toString().trim()); } catch (NumberFormatException e) { /* 空白 */ }
      if (n < 1 || n > 600) in.setError("請輸入 1 到 600"); else add(n); };
    in.setOnEditorActionListener((v, a, e) -> { go.run(); return true; });
    row.addView(in, new LinearLayout.LayoutParams(0, -2, 2)); row.addView(Ui.button(this, "加上去", go), new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1));
    box.addView(row); setContentView(box);
  }
  private void add(int n) {
    int did = Store.add(this, true, n);
    Toast.makeText(this, did > 0 ? Store.name(this, true) + " +" + did + " 分 💪" : "今天已經記滿囉", Toast.LENGTH_SHORT).show();
    Widget.refresh(this); SyncJob.soon(this); finish();
  }
}
