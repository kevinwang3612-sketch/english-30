package io.github.kevinwang3612.checkin;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** 有網路時在背景同步；沒網路時系統會等到連線再執行。 */
public class SyncJob extends JobService {
  static void soon(Context c) {
    if (!Store.connected(c)) return;
    c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(1, new ComponentName(c, SyncJob.class))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(800).setBackoffCriteria(30000, JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());
  }
  @Override public boolean onStartJob(JobParameters p) {
    Context app = getApplicationContext();
    new Thread(() -> { boolean again = Sync.run(app); Widget.refresh(app); jobFinished(p, again); }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return true; }
}
