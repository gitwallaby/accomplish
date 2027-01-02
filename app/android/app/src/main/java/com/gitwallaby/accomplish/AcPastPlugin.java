package com.gitwallaby.accomplish;

import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * ページと、ウィジェット『過去問』(PastWidget)の受け渡し。
 * state({text})=一覧の要約を渡す(変わったときだけ描き直す) / take() → {open}(ウィジェットを押して開いたなら true。1回だけ) / 知らせ open=アプリを開いている間に押された
 */
@CapacitorPlugin(name = "AcPast")
public class AcPastPlugin extends Plugin {
    private boolean open;

    @Override
    public void load() {
        read(getActivity().getIntent());
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (read(intent)) notifyListeners("open", new JSObject());
    }

    /** ウィジェットから開いたか。履歴から開き直したときは数えない */
    private synchronized boolean read(Intent intent) {
        if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return false;
        if (!intent.getBooleanExtra(PastWidget.OPEN_KEY, false)) return false;
        intent.removeExtra(PastWidget.OPEN_KEY);
        open = true;
        return true;
    }

    @PluginMethod
    public synchronized void take(PluginCall call) {
        JSObject o = new JSObject();
        o.put("open", open);
        open = false;
        call.resolve(o);
    }

    @PluginMethod
    public void state(PluginCall call) {
        if (PastState.report(PastWidget.box(getContext()), call.getString("text", ""))) PastWidget.refresh(getContext());
        call.resolve();
    }
}
