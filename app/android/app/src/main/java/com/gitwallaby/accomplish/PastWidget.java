package com.gitwallaby.accomplish;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/**
 * ホーム画面のウィジェット『過去問』。アプリの過去問の画面と同じ、科目×年度の一覧。中身の決まりは PastState。
 * 見るだけで、ボタンは置かない(記録は通知とアプリに任せる)。どこを押しても、アプリの過去問の画面が開く。
 * 描き直すのは、アプリが新しい要約を渡したときと、3時間ごと(日付が変わったら、計画の下線をその日のものにする)。
 * 背を低くして置いたときは、科目ごとの数と上の言葉を省いて、マスを読めるようにする。
 */
public class PastWidget extends AppWidgetProvider {
    static final String OPEN_KEY = "past_open";

    private static final int[] HEAD = { R.id.past_h0, R.id.past_h1, R.id.past_h2 };
    private static final int[] WORD = { R.id.past_t0, R.id.past_t1, R.id.past_t2 };
    /** これより低ければ「小さい」(dp) */
    private static final int LOW = 250;
    private static final int[] CELL = { R.id.past_c0, R.id.past_c1, R.id.past_c2, R.id.past_c3, R.id.past_c4, R.id.past_c5, R.id.past_c6, R.id.past_c7, R.id.past_c8, R.id.past_c9 };
    private static final int[] BACK = { R.drawable.past_0, R.drawable.past_1, R.drawable.past_2, R.drawable.past_3 };
    private static final int[] BACK_PLAN = { R.drawable.past_0p, R.drawable.past_1p, R.drawable.past_2p, R.drawable.past_3p };
    private static final int[] INK = { Color.rgb(0xCD, 0xBF, 0xCA), Color.rgb(0x9A, 0xE3, 0xBA), Color.rgb(0xCD, 0xBF, 0xCA), Color.rgb(0x0C, 0x2A, 0x1B) };

    /** 置き場(アプリの中だけのファイル) */
    static SeatState.Box box(Context context) {
        final SharedPreferences p = context.getSharedPreferences("past_widget", Context.MODE_PRIVATE);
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
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        PastState.Sheet s = PastState.sheet(box(context), PlanReceiver.now().substring(0, 10));
        for (int id : ids) {
            int h = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            manager.updateAppWidget(id, views(context, s, h > 0 && h < LOW));
        }
    }

    /** 大きさが変わったとき */
    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        onUpdate(context, manager, new int[] { id });
    }

    /** 置いてある全部のウィジェットを描き直す */
    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PastWidget.class));
        if (ids.length > 0) new PastWidget().onUpdate(context, manager, ids);
    }

    static RemoteViews views(Context context, PastState.Sheet s, boolean small) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_past);
        boolean has = !s.rows.isEmpty();
        v.setViewVisibility(R.id.past_empty, has ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.past_head, has ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.past_rows, has ? View.VISIBLE : View.GONE);
        for (int i = 0; i < HEAD.length; i++) {
            v.setTextViewText(HEAD[i], s.head[i]);
            v.setTextViewTextSize(HEAD[i], TypedValue.COMPLEX_UNIT_SP, small ? 13 : 17);
            v.setViewVisibility(WORD[i], small ? View.GONE : View.VISIBLE);
        }
        v.removeAllViews(R.id.past_rows);
        for (PastState.Row r : s.rows) v.addView(R.id.past_rows, row(context, r, small));
        v.setContentDescription(R.id.past_root, context.getString(R.string.widget_past) + " " + s.head[0]);
        v.setOnClickPendingIntent(R.id.past_root, open(context));
        return v;
    }

    private static RemoteViews row(Context context, PastState.Row r, boolean small) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.row_past);
        v.setTextViewText(R.id.past_name, r.name);
        v.setTextViewText(R.id.past_n, r.count);
        v.setViewVisibility(R.id.past_n, small ? View.GONE : View.VISIBLE);
        for (int j = 0; j < CELL.length; j++) {
            if (j >= r.cells.size()) {
                v.setViewVisibility(CELL[j], View.INVISIBLE);
                continue;
            }
            PastState.Cell c = r.cells.get(j);
            v.setTextViewText(CELL[j], c.label);
            // 小さいときは、丸が字に重なるので、字の色で表す
            boolean dot = small && c.mark == 2;
            v.setTextColor(CELL[j], INK[dot ? 1 : c.mark]);
            v.setInt(CELL[j], "setBackgroundResource", (c.plan ? BACK_PLAN : BACK)[dot ? 0 : c.mark]);
        }
        return v;
    }

    private static PendingIntent open(Context context) {
        Intent i = new Intent(context, MainActivity.class).setAction("com.gitwallaby.accomplish.PAST_OPEN").putExtra(OPEN_KEY, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(context, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
