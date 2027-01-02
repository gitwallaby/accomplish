package com.gitwallaby.accomplish;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * ホーム画面の小さいボタン『着席』。押すと、アプリを開かずに着席の時刻を端末に置く(アプリを開いたときに記録へ入る)。
 * ふだんは机に向かう人の絵だけ、座っている間は絵の下に時刻を出し、押すとアプリが開く(終了と時刻の直しはアプリで)。
 */
public class SeatWidget extends AppWidgetProvider {
    private static final String TAP = "com.gitwallaby.accomplish.SEAT_TAP";

    /** 置き場(アプリの中だけのファイル)。commit で、戻る前に書き終える */
    static SeatState.Box box(Context context) {
        final SharedPreferences p = context.getSharedPreferences("seat_widget", Context.MODE_PRIVATE);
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

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!TAP.equals(intent.getAction())) {
            super.onReceive(context, intent);
            return;
        }
        String now = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(new Date());
        if (SeatState.press(box(context), now)) {
            Toast.makeText(context, now.substring(11) + " に着席", Toast.LENGTH_SHORT).show();
        }
        refresh(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        String at = SeatState.shown(box(context));
        for (int id : ids) manager.updateAppWidget(id, views(context, at));
    }

    /** 置いてある全部のウィジェットを描き直す */
    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, SeatWidget.class));
        if (ids.length > 0) new SeatWidget().onUpdate(context, manager, ids);
    }

    private static RemoteViews views(Context context, String at) {
        boolean seated = at.length() >= 16;
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_seat);
        v.setInt(R.id.widget_seat_root, "setBackgroundResource", seated ? R.drawable.widget_seat_on : R.drawable.widget_seat_off);
        v.setImageViewResource(R.id.widget_seat_icon, seated ? R.drawable.seat_desk_on : R.drawable.seat_desk_off);
        v.setViewVisibility(R.id.widget_seat_text, seated ? View.VISIBLE : View.GONE);
        v.setTextViewText(R.id.widget_seat_text, seated ? at.substring(11) : "");
        v.setContentDescription(R.id.widget_seat_root, context.getString(R.string.widget_seat) + (seated ? " " + at.substring(11) : ""));
        v.setOnClickPendingIntent(R.id.widget_seat_root, seated ? open(context) : tap(context));
        return v;
    }

    private static PendingIntent tap(Context context) {
        Intent i = new Intent(context, SeatWidget.class);
        i.setAction(TAP);
        return PendingIntent.getBroadcast(context, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent open(Context context) {
        Intent i = new Intent(context, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
