package com.gitwallaby.accomplish;

import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * ページと、計画のリマインド通知・ウィジェット『計画』(PlanReceiver・PlanWidget)の受け渡し。
 * take() → {ops, edit}(まだ記録に入れていない操作と、直したい計画のしるし) / ack({ops, edit})=記録に入れた・開いた
 * state({items, reminds})=向こう数日の計画と知らせの並び(予約を入れ直す) / 知らせ press=アプリを開いている間に押された
 */
@CapacitorPlugin(name = "AcPlan")
public class AcPlanPlugin extends Plugin {
    private static AcPlanPlugin live;

    @Override
    public void load() {
        live = this;
        read(getActivity().getIntent());
    }

    @Override
    protected void handleOnDestroy() {
        if (live == this) live = null;
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (read(intent)) poke();
    }

    /** 『修正』で開いたときの、計画のしるし。履歴から開き直したときは使わない */
    private boolean read(Intent intent) {
        if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return false;
        String key = intent.getStringExtra(PlanReceiver.EDIT_KEY);
        if (key == null || key.isEmpty()) return false;
        intent.removeExtra(PlanReceiver.EDIT_KEY);
        PlanState.askEdit(PlanReceiver.box(getContext()), key);
        return true;
    }

    /** アプリが動いていれば、押されたことを知らせる */
    static void poke() {
        AcPlanPlugin p = live;
        if (p != null) p.notifyListeners("press", new JSObject());
    }

    @PluginMethod
    public void take(PluginCall call) {
        SeatState.Box b = PlanReceiver.box(getContext());
        JSObject o = new JSObject();
        o.put("ops", PlanState.ops(b));
        o.put("edit", PlanState.edit(b));
        call.resolve(o);
    }

    @PluginMethod
    public void ack(PluginCall call) {
        PlanState.ack(PlanReceiver.box(getContext()), call.getString("ops", ""), call.getString("edit", ""));
        PlanWidget.refresh(getContext());
        call.resolve();
    }

    @PluginMethod
    public void state(PluginCall call) {
        PlanState.report(PlanReceiver.box(getContext()), call.getString("items", ""), call.getString("reminds", ""));
        PlanReceiver.schedule(getContext());
        PlanWidget.refresh(getContext());
        call.resolve();
    }
}
