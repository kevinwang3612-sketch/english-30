package io.github.kevinwang3612.checkin;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

/** 小工具上的按鈕。 */
public class Taps extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    String a = String.valueOf(i.getAction()), msg = null;
    if (a.equals("soak")) msg = Store.add(c, false, 1) > 0 ? Store.name(c, false) + " +1 次" : "一天最多記 9 次喔";
    else if (a.equals("undo")) msg = Store.undo(c) ? "已復原上一筆" : "沒有可以復原的紀錄";
    else if (a.equals("sync")) msg = Store.connected(c) ? "更新中…" : "還沒連線同步，先記在手機裡";
    if (msg != null) Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    Widget.refresh(c); SyncJob.soon(c);
  }
}
