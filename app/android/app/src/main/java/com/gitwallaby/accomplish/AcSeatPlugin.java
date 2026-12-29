package com.gitwallaby.accomplish;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * ページと着席ウィジェット(SeatWidget)の受け渡し。
 * take() → {at}(まだ記録に入れていない着席の時刻。無ければ空) / ack({at})=記録に入れた / state({at})=いま座っている時刻を知らせる
 */
@CapacitorPlugin(name = "AcSeat")
public class AcSeatPlugin extends Plugin {

    @PluginMethod
    public void take(PluginCall call) {
        JSObject o = new JSObject();
        o.put("at", SeatState.take(SeatWidget.box(getContext())));
        call.resolve(o);
    }

    @PluginMethod
    public void ack(PluginCall call) {
        SeatState.ack(SeatWidget.box(getContext()), call.getString("at", ""));
        SeatWidget.refresh(getContext());
        call.resolve();
    }

    @PluginMethod
    public void state(PluginCall call) {
        SeatState.report(SeatWidget.box(getContext()), call.getString("at", ""));
        SeatWidget.refresh(getContext());
        call.resolve();
    }
}
