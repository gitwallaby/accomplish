package com.gitwallaby.accomplish;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

/**
 * ホーム画面のウィジェット『計画』。今日のまだの計画を1つ出し、『これから』『途中』『達成』はアプリを開かずに記録、『修正』は直し画面を開く。
 * 『着席』(SeatWidget)は小さい1つのボタンのまま別に残す。ボタンを受けるのは PlanReceiver。
 */
public class PlanWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, views(context));
    }

    /** 置いてある全部のウィジェットを描き直す */
    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PlanWidget.class));
        if (ids.length > 0) new PlanWidget().onUpdate(context, manager, ids);
    }

    private static RemoteViews views(Context context) {
        SeatState.Box b = PlanReceiver.box(context);
        String today = PlanReceiver.now().substring(0, 10);
        PlanState.Item i = PlanState.shown(b, today);
        int[] n = PlanState.count(b, today);
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_plan);
        v.setTextViewText(R.id.plan_count, n[1] == 0 ? "" : n[0] + "/" + n[1]);
        v.setViewVisibility(R.id.plan_next, n[1] - n[0] > 1 ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.plan_next, PlanReceiver.next(context));
        v.setViewVisibility(R.id.plan_buttons, i == null ? View.GONE : View.VISIBLE);
        v.setOnClickPendingIntent(R.id.plan_text, PlanReceiver.edit(context, i == null ? "" : i.key));
        if (i == null) {
            v.setTextViewText(R.id.plan_head, context.getString(R.string.widget_plan));
            v.setTextViewText(R.id.plan_name, n[1] == 0 ? "計画なし" : "全部終えました");
            return v;
        }
        String st = PlanState.GO.equals(i.st) ? "開始 " + i.at : PlanState.MID.equals(i.st) ? "途中 " + i.at : i.time;
        v.setTextViewText(R.id.plan_head, st.isEmpty() ? context.getString(R.string.widget_plan) : st);
        v.setTextViewText(R.id.plan_name, i.goal.isEmpty() ? i.name : i.name + " → " + i.goal);
        v.setViewVisibility(R.id.plan_go, i.st.isEmpty() ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.plan_go, PlanReceiver.op(context, i.key, PlanState.GO));
        v.setOnClickPendingIntent(R.id.plan_mid, PlanReceiver.op(context, i.key, PlanState.MID));
        v.setOnClickPendingIntent(R.id.plan_done, PlanReceiver.op(context, i.key, PlanState.DONE));
        v.setOnClickPendingIntent(R.id.plan_edit, PlanReceiver.edit(context, i.key));
        return v;
    }
}
