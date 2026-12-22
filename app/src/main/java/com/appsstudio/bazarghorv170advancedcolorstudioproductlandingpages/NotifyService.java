package com.appsstudio.bazarghorv170advancedcolorstudioproductlandingpages;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

public class NotifyService extends JobService {
    private static final int JOB_ID = 7421;
    private static final String CHANNEL_ID = "apps_studio_updates";
    private static final String PREFS = "apps_studio_notify";
    private static final String PROJECT_ID = "appstudio-3c47e";
    private static final String API_KEY = "AIzaSyCV-UTOJ6V2jHEZSuciovbkFv0k5qBBla8";
    private static final String APP_PKG = "com.appsstudio.bazarghorv170advancedcolorstudioproductlandingpages";

    public static void schedule(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (sp.getLong("since", 0L) == 0L) sp.edit().putLong("since", System.currentTimeMillis()).apply();
            JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo ji : js.getAllPendingJobs()) {
                if (ji.getId() == JOB_ID) return;
            }
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, NotifyService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(15L * 60L * 1000L)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception e) {
        }
    }

    public static void fetchAndNotify(Context ctx) {
        HttpURLConnection c = null;
        try {
            String u = "https://firestore.googleapis.com/v1/projects/" + PROJECT_ID + "/databases/(default)/documents/notifications/" + APP_PKG + "?key=" + API_KEY;
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            if (c.getResponseCode() != 200) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JSONObject f = new JSONObject(sb.toString()).getJSONObject("fields");
            String id = f.getJSONObject("id").getString("stringValue");
            String title = f.getJSONObject("title").getString("stringValue");
            String body = f.getJSONObject("body").getString("stringValue");
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long idNum = Long.parseLong(id);
            if (id.equals(sp.getString("last", "")) || idNum <= sp.getLong("since", 0L)) return;
            sp.edit().putString("last", id).apply();
            show(ctx, title, body, (int) (idNum % 100000L));
        } catch (Exception e) {
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static void show(Context ctx, String title, String body, int nid) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "Updates", NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent li = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        PendingIntent pi = null;
        if (li != null) pi = PendingIntent.getActivity(ctx, 0, li, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(ctx, CHANNEL_ID) : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.ic_dialog_info);
        b.setContentTitle(title);
        b.setContentText(body);
        b.setStyle(new Notification.BigTextStyle().bigText(body));
        b.setAutoCancel(true);
        if (pi != null) b.setContentIntent(pi);
        nm.notify(nid, b.build());
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            fetchAndNotify(getApplicationContext());
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
