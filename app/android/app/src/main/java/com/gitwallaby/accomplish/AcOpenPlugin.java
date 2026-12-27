package com.gitwallaby.accomplish;

import android.content.Intent;
import android.net.Uri;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * 自作のアプリを開く部品。ロジックチャートは「logicchart://open?…」、body_make は「bodymake://…」。
 * open({url}) → { opened }(アプリが入っていない・受け付けないときは false。ページ側がサイトで開く)
 */
@CapacitorPlugin(name = "AcOpen")
public class AcOpenPlugin extends Plugin {

    @PluginMethod
    public void open(PluginCall call) {
        String url = call.getString("url");
        if (url == null || !(url.startsWith("logicchart://") || url.startsWith("bodymake://"))) {
            call.reject("開けない住所です");
            return;
        }
        JSObject o = new JSObject();
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            o.put("opened", true);
        } catch (Exception e) {
            o.put("opened", false);
        }
        call.resolve(o);
    }
}
