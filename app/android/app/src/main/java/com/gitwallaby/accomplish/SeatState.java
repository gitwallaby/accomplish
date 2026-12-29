package com.gitwallaby.accomplish;

/**
 * 着席ウィジェットの状態の決まり(Android を知らない部品)。置き場には2つだけ置く。
 *   pending = ウィジェットで押した時刻で、アプリがまだ記録に入れていないもの
 *   app     = アプリが知らせてきた「いま座っている時刻」(座っていなければ空)
 * 時刻の形は YYYY-MM-DDTHH:MM(ページの記録と同じ)。
 */
public final class SeatState {
    /** 値の置き場。put は保存できたら true */
    public interface Box {
        String get(String key);
        boolean put(String key, String value);
    }

    private static final String PENDING = "pending";
    private static final String APP = "app";

    private SeatState() {}

    static boolean valid(String at) {
        return at != null && at.matches("\\d{4}-\\d{2}-\\d{2}T([01]\\d|2[0-3]):[0-5]\\d");
    }

    /** ウィジェットに出す「座っている時刻」。座っていなければ空 */
    public static String shown(Box b) {
        String p = b.get(PENDING);
        return p.length() > 0 ? p : b.get(APP);
    }

    /** ウィジェットを押した。座っていなければその時刻を置いて true(座っていれば何もしない) */
    public static boolean press(Box b, String now) {
        if (shown(b).length() > 0 || !valid(now)) return false;
        return b.put(PENDING, now);
    }

    /** アプリが記録に入れるために読む(まだ消さない) */
    public static String take(Box b) {
        return b.get(PENDING);
    }

    /** アプリが記録に入れ終わった。同じ時刻のときだけ消す */
    public static void ack(Box b, String at) {
        if (at != null && at.equals(b.get(PENDING))) b.put(PENDING, "");
    }

    /** アプリが「いま座っている時刻」を知らせた */
    public static void report(Box b, String at) {
        b.put(APP, valid(at) ? at : "");
    }
}
