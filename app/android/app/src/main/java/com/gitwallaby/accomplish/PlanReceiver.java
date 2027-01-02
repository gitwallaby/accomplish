package com.gitwallaby.accomplish;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import androidx.core.app.NotificationCompat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 計画のリマインド通知(決めた時刻に出す・ボタンを受ける)。決まりは PlanState。
 * 『これから』『まだ途中』『達成』は、アプリを開かずに端末に置く(アプリを開いたときに記録へ入る)。『計画修正』は、その計画の直し画面を開く。
 * 『これから』=まだやっていない、後でやる。始めた時刻は出さず、通知を残して、あとで『まだ途中』『達成』を押せるようにする。
 * Android の決まりの通知ボタンは3つまでなので、4つ並べるために中身を自分の形(note_plan)で出す。たたんだ形は高さが足りないので、題と計画だけ(広げると4つのボタンが出る)。
 */
public class PlanReceiver extends BroadcastReceiver {
    private static final String PKG = "com.gitwallaby.accomplish.";
    private static final String FIRE = PKG + "PLAN_FIRE";
    private static final String OP = PKG + "PLAN_OP";
    static final String EDIT_KEY = "plan_edit";

    private static final String CHANNEL = "plan";
    private static final int NOTE = 7300;
    private static final int FIRST = 7300;
    private static final int LAST = 7599;

    /** 置き場(アプリの中だけのファイル)。commit で、戻る前に書き終える */
    static SeatState.Box box(Context context) {
        final SharedPreferences p = context.getSharedPreferences("plan_state", Context.MODE_PRIVATE);
        return new SeatState.Box() {
            @Override
            public String get(String key) {
                return p.getString(key, "");
            }

            @Override
            public boolean put(String key, String value) {
                return p.edit().putString(key, value).commit();
            }
        };
    }

    static String now() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(new Date());
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String a = intent.getAction();
        if (FIRE.equals(a)) {
            PlanState.Remind r = PlanState.due(box(context), intent.getIntExtra("id", 0));
            if (r != null) show(context, r.key, r.title, r.body, false);
        } else if (OP.equals(a)) {
            press(context, intent.getStringExtra("key"), intent.getStringExtra("op"));
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            schedule(context);
        }
    }

    private static void press(Context context, String key, String op) {
        SeatState.Box b = box(context);
        String now = now();
        if (PlanState.press(b, key, op, now)) {
            String t = now.substring(11);
            Toast.makeText(context, PlanState.GO.equals(op) ? "これから" : PlanState.MID.equals(op) ? t + " まだ途中" : t + " 達成", Toast.LENGTH_SHORT).show();
            AcPlanPlugin.poke();
        }
        PlanState.Item i = PlanState.find(b, key);
        if (PlanState.GO.equals(op) && shownNow(context, key)) {
            show(context, key, context.getString(R.string.plan_go), i == null ? "" : i.name, true);
        } else if (!PlanState.GO.equals(op)) {
            manager(context).cancel(key, NOTE);
        }
    }

    private static NotificationManager manager(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    /** その計画の通知が、いま出ているか */
    private static boolean shownNow(Context context, String key) {
        for (android.service.notification.StatusBarNotification s : manager(context).getActiveNotifications()) {
            if (s.getId() == NOTE && key.equals(s.getTag())) return true;
        }
        return false;
    }

    /** 通知の中身。buttons=4つのボタンの段を出すか・lines=計画の文の行数 */
    private static RemoteViews views(Context context, String key, String title, String body, boolean buttons, int lines) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.note_plan);
        v.setTextViewText(R.id.note_title, title);
        v.setTextViewText(R.id.note_body, body);
        v.setInt(R.id.note_body, "setMaxLines", lines);
        v.setViewVisibility(R.id.note_buttons, buttons ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.note_go, op(context, key, PlanState.GO));
        v.setOnClickPendingIntent(R.id.note_mid, op(context, key, PlanState.MID));
        v.setOnClickPendingIntent(R.id.note_done, op(context, key, PlanState.DONE));
        v.setOnClickPendingIntent(R.id.note_edit, edit(context, key));
        return v;
    }

    private static void show(Context context, String key, String title, String body, boolean again) {
        NotificationManager m = manager(context);
        NotificationChannel c = new NotificationChannel(CHANNEL, context.getString(R.string.channel_plan), NotificationManager.IMPORTANCE_HIGH);
        m.createNotificationChannel(c);
        Notification note = new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ac)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views(context, key, title, body, false, 1))
            .setCustomHeadsUpContentView(views(context, key, title, body, true, 1))
            .setCustomBigContentView(views(context, key, title, body, true, 4))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(again)
            .setAutoCancel(true)
            .setContentIntent(edit(context, key))
            .build();
        // 通知が許可されていなければ、何も出ないだけ(Android が捨てる)
        m.notify(key, NOTE, note);
    }

    private static Uri uri(String kind, String key) {
        return new Uri.Builder().scheme("acplan").authority(kind).appendPath(key).build();
    }

    /** ボタン(アプリを開かない) */
    static PendingIntent op(Context context, String key, String op) {
        Intent i = new Intent(context, PlanReceiver.class).setAction(OP).setData(uri(op, key)).putExtra("key", key).putExtra("op", op);
        return PendingIntent.getBroadcast(context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** 『計画修正』= アプリを開いて、その計画の直し画面へ(key が空なら開くだけ) */
    static PendingIntent edit(Context context, String key) {
        Intent i = new Intent(context, MainActivity.class).setAction(PKG + "PLAN_EDIT").setData(uri("edit", key)).putExtra(EDIT_KEY, key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent fire(Context context, int id) {
        Intent i = new Intent(context, PlanReceiver.class).setAction(FIRE).putExtra("id", id);
        return PendingIntent.getBroadcast(context, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** 前の予約を全部外して、置き場の知らせの並びを入れ直す */
    static void schedule(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        for (int id = FIRST; id <= LAST; id++) am.cancel(fire(context, id));
        boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms();
        for (PlanState.Remind r : PlanState.reminds(box(context), System.currentTimeMillis())) {
            if (r.id < FIRST || r.id > LAST) continue;
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, fire(context, r.id));
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.at, fire(context, r.id));
        }
    }
}
