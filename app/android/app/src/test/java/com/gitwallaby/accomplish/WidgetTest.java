package com.gitwallaby.accomplish;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** ウィジェット『過去問』を本物の Android の描き方で描いてみる試験と、通知の『これから』の試験。中身はダミー。GitHub の「ウィジェットの確認」が動かす */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, application = Application.class, qualifiers = "ja-w411dp-h891dp-xhdpi")
public class WidgetTest {
    private static final String[] SUBJ = { "憲法", "行政", "民法", "商法", "民訴", "刑法", "刑訴", "民実", "刑実", "労働" };

    private final Context context = RuntimeEnvironment.getApplication();

    private static String dummy() {
        StringBuilder t = new StringBuilder("h\t38/100\t27/100\t1234通");
        for (int i = 0; i < 10; i++) {
            t.append("\nr\t").append(SUBJ[i]).append("\t").append(i == 2 ? 10 : i).append("/10\t").append(i == 0 ? "" : (i * 3) + "通").append("\t");
            for (int j = 0; j < 10; j++) t.append(j > 0 ? "," : "").append(i == 9 && j > 2 ? "水" + (j - 2) : j < 4 ? "H" + (27 + j) : "R" + (j - 3)).append(":").append(i == 2 || j < i - 2 ? 3 : j < i ? 1 : j == i ? 2 : 0);
        }
        return t + "\np\t2026-12-26\t0.9,2.1,5.5,7.5";
    }

    private View draw(int w, int h, String name) throws Exception {
        float d = context.getResources().getDisplayMetrics().density;
        PastState.report(PastWidget.box(context), dummy());
        FrameLayout host = new FrameLayout(context);
        View v = PastWidget.views(context, PastState.sheet(PastWidget.box(context), "2026-12-26"), h < 250).apply(context, host);
        host.addView(v);
        int pw = Math.round(w * d), ph = Math.round(h * d);
        for (int i = 0; i < 2; i++) {
            host.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY));
            host.layout(0, 0, pw, ph);
        }
        Bitmap b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        host.draw(new Canvas(b));
        File dir = new File(System.getProperty("java.io.tmpdir"), "widget_shots");
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        return host;
    }

    private static void fits(TextView t) {
        assertTrue("大きさがある " + t.getText(), t.getWidth() > 0 && t.getHeight() > 0);
        if (t.length() == 0) return;
        assertEquals("1行に収まる " + t.getText(), 1, t.getLayout().getLineCount());
        assertTrue("横に収まる " + t.getText() + " " + t.getLayout().getLineWidth(0) + "/" + t.getWidth(), t.getLayout().getLineWidth(0) <= t.getWidth() + 1);
        assertTrue("縦に収まる " + t.getText() + " " + t.getLayout().getHeight() + "/" + t.getHeight(), t.getLayout().getHeight() <= t.getHeight() + 2);
    }

    private void check(View v) {
        ViewGroup rows = v.findViewById(R.id.past_rows);
        assertEquals(10, rows.getChildCount());
        for (int i = 0; i < 10; i++) {
            ViewGroup r = (ViewGroup) rows.getChildAt(i);
            assertEquals("科目の欄と10マス", 11, r.getChildCount());
            fits(r.findViewById(R.id.past_name));
            if (r.findViewById(R.id.past_n).getVisibility() == View.VISIBLE) fits(r.findViewById(R.id.past_n));
            for (int j = 1; j <= 10; j++) {
                assertEquals(View.VISIBLE, r.getChildAt(j).getVisibility());
                fits((TextView) r.getChildAt(j));
            }
        }
        fits(v.findViewById(R.id.past_h0));
        fits(v.findViewById(R.id.past_h1));
        fits(v.findViewById(R.id.past_h2));
    }

    @Test
    public void drawsAtEverySize() throws Exception {
        check(draw(330, 360, "past_330x360"));
        check(draw(280, 280, "past_280x280"));
        check(draw(250, 250, "past_250x250"));
        check(draw(180, 180, "past_180x180"));
        check(draw(390, 560, "past_390x560"));
    }

    @Test
    public void emptyBeforeFirstReport() {
        View v = PastWidget.views(context, PastState.sheet(PastWidget.box(context), "2026-12-26"), false).apply(context, new FrameLayout(context));
        assertEquals(View.VISIBLE, v.findViewById(R.id.past_empty).getVisibility());
        assertEquals(View.GONE, v.findViewById(R.id.past_rows).getVisibility());
    }

    @Test
    public void tapOpensPast() throws Exception {
        View v = draw(330, 360, "past_tap");
        v.findViewById(R.id.past_root).performClick();
        Intent i = Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertNotNull(i);
        assertTrue(i.getBooleanExtra(PastWidget.OPEN_KEY, false));
        assertEquals(MainActivity.class.getName(), i.getComponent().getClassName());
    }

    /** 『これから』: 通知は残り、開始の時刻は出ない。始まりの知らせも鳴る */
    @Test
    public void laterKeepsNoteWithoutStart() {
        String key = "2026-12-26|p";
        PlanState.report(PlanReceiver.box(context), key + "\t2026-12-26\t09:00\t起案 1本\t合格\t\t", "7300\t1000\t" + key + "\t09:00 から計画(15分前)\t起案 1本\tb\n7301\t2000\t" + key + "\t09:00 計画の始まり\t起案 1本\ts");
        fire(7300);
        assertEquals("09:00 から計画(15分前)", title(key));
        new PlanReceiver().onReceive(context, new Intent("com.gitwallaby.accomplish.PLAN_OP").putExtra("key", key).putExtra("op", "go"));
        assertEquals("これから", title(key));
        fire(7301);
        assertEquals("09:00 計画の始まり", title(key));
        new PlanReceiver().onReceive(context, new Intent("com.gitwallaby.accomplish.PLAN_OP").putExtra("key", key).putExtra("op", "mid"));
        assertNull(title(key));
    }

    private void fire(int id) {
        new PlanReceiver().onReceive(context, new Intent("com.gitwallaby.accomplish.PLAN_FIRE").putExtra("id", id));
    }

    private String title(String tag) {
        for (StatusBarNotification s : ((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).getActiveNotifications()) {
            if (tag.equals(s.getTag())) return String.valueOf(s.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE));
        }
        return null;
    }
}
