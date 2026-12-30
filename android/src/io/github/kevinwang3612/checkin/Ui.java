package io.github.kevinwang3612.checkin;

import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
  private Ui() {}
  static int dp(Context c, int n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
  static LinearLayout column(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
  static TextView text(Context c, String s, int sp) { TextView t = new TextView(c); t.setText(s); t.setTextSize(sp); t.setTextColor(c.getColor(R.color.ink)); t.setPadding(0, dp(c, 4), 0, dp(c, 4)); return t; }
  static Button button(Context c, String s, Runnable r) { Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setOnClickListener(v -> r.run()); return b; }
}
