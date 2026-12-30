package io.github.kevinwang3612.checkin;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;

public class Widget extends AppWidgetProvider {
  static final String SITE = "https://kevinwang3612-sketch.github.io/english-30/#today";
  static final int BLUE = 0xFF2E86C1;

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { refresh(c); SyncJob.soon(c); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { refresh(c); }

  static void refresh(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
    for (int id : ids) {
      if (Build.VERSION.SDK_INT >= 31) {
        Map<SizeF, RemoteViews> v = new HashMap<>();
        v.put(new SizeF(110, 100), views(c, false)); v.put(new SizeF(290, 110), views(c, true));
        m.updateAppWidget(id, new RemoteViews(v));
      } else m.updateAppWidget(id, views(c, m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) >= 290));
    }
    // 過了午夜重畫一次，換成新的一天
    if (ids.length > 0) c.getSystemService(AlarmManager.class).set(AlarmManager.RTC,
        LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 3000, tap(c, "midnight"));
  }

  private static PendingIntent tap(Context c, String action) {
    return PendingIntent.getBroadcast(c, 0, new Intent(c, Taps.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static RemoteViews views(Context c, boolean wide) {
    RemoteViews v = new RemoteViews(c.getPackageName(), wide ? R.layout.widget_wide : R.layout.widget_small);
    JSONObject log = Store.log(c);
    LocalDate mon = Core.monday(LocalDate.now());
    int m = Core.week(log, mon, true), last = Core.week(log, mon.minusDays(7), true), s = Core.week(log, mon, false), goal = Store.goal(c);
    boolean ex = Store.show(c, true), soak = Store.show(c, false);
    String en = Store.name(c, true), sn = Store.name(c, false);
    String cmp = last > 0 && m > last ? "比上週多 " + (m - last) + " 分 🎉" : last > 0 ? "上週 " + last + " 分" : "慢慢累積就好";
    if (wide) v.setTextViewText(R.id.title, "本週" + (ex ? en : sn));
    v.setTextViewText(R.id.hero, ex ? m + " 分" : s + " 次");
    v.setTextViewText(R.id.sub, ex ? cmp : s >= goal ? "達標啦 🎉" : "目標 " + goal + " 次");
    v.setTextViewText(R.id.soaks, sn + " " + (s < goal ? s + "/" + goal + " 次" : s + " 次 ✓"));
    v.setViewVisibility(R.id.soaks, ex && soak ? View.VISIBLE : View.GONE);
    v.setViewVisibility(R.id.btn_ex, ex ? View.VISIBLE : View.GONE);
    v.setViewVisibility(R.id.btn_soak, soak ? View.VISIBLE : View.GONE);
    v.setTextViewText(R.id.btn_ex, (wide ? "＋ " : "") + en);
    v.setTextViewText(R.id.btn_soak, (wide ? "＋ " : "") + sn);
    v.setContentDescription(R.id.btn_ex, "記錄" + en + "分鐘數");
    v.setContentDescription(R.id.btn_soak, sn + "加一次");
    v.setViewVisibility(R.id.btn_undo, Store.canUndo(c) ? View.VISIBLE : View.INVISIBLE);
    v.setImageViewBitmap(R.id.wave, wave(ex ? m / (float) (last > 0 ? last : 30) : s / (float) goal));
    if (wide) {
      v.setImageViewBitmap(R.id.bars, bars(log, mon, ex, soak));
      StringBuilder say = new StringBuilder("本週每天：");
      for (int i = 0; i < 7; i++) say.append("週").append("一二三四五六日".charAt(i)).append(Core.minutes(log, mon.plusDays(i))).append("分").append(Core.soaks(log, mon.plusDays(i))).append("次 ");
      v.setContentDescription(R.id.bars, say);
    }
    v.setOnClickPendingIntent(R.id.btn_ex, PendingIntent.getActivity(c, 0, new Intent(c, LogActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    v.setOnClickPendingIntent(R.id.btn_soak, tap(c, "soak"));
    v.setOnClickPendingIntent(R.id.btn_undo, tap(c, "undo"));
    v.setOnClickPendingIntent(R.id.btn_sync, tap(c, "sync"));
    v.setOnClickPendingIntent(R.id.open, PendingIntent.getActivity(c, 1, new Intent(Intent.ACTION_VIEW, Uri.parse(SITE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    return v;
  }

  /** 水面隨本週進度上升。半透明藍，淺色和深色背景都看得清楚。 */
  private static Bitmap wave(float f) {
    int w = 360, h = 180; f = Math.max(0, Math.min(1, f));
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(BLUE);
    for (int i = 0; i < 2; i++) {
      float y = h - 14 - f * (h - 44) + i * 9; Path q = new Path(); q.moveTo(-i * 60, y);
      for (int x = -i * 60, k = 0; x < w; x += 90, k++) q.rQuadTo(45, k % 2 == 0 ? -14 : 14, 90, 0);
      q.lineTo(w + 90, h); q.lineTo(-90, h); q.close(); p.setAlpha(46); g.drawPath(q, p);
    }
    return b;
  }

  /** 每天的運動長條；有泡腳的那天下面有一個點。 */
  private static Bitmap bars(JSONObject log, LocalDate mon, boolean ex, boolean soak) {
    int w = 280, h = 220, dot = soak ? 26 : 0; float top = 1;
    for (int i = 0; i < 7; i++) top = Math.max(top, Core.minutes(log, mon.plusDays(i)));
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(BLUE);
    for (int i = 0; i < 7; i++) {
      float x = i * 40 + 10, base = h - dot; int m = Core.minutes(log, mon.plusDays(i));
      if (ex) { p.setAlpha(60); g.drawRoundRect(new RectF(x, 0, x + 20, base), 10, 10, p);
        if (m > 0) { p.setAlpha(255); g.drawRoundRect(new RectF(x, base - Math.max(20, base * m / top), x + 20, base), 10, 10, p); } }
      if (soak && Core.soaks(log, mon.plusDays(i)) > 0) { p.setAlpha(255); g.drawCircle(x + 10, h - 10, 9, p); }
    }
    return b;
  }
}
