package com.gitwallaby.accomplish;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 計画のリマインド通知とウィジェット『計画』の決まり(Android を知らない部品)。置き場には次のものだけ置く。
 *   ops     = 通知・ウィジェットで押した操作で、アプリがまだ記録に入れていないもの(1行 = しるし・操作・時刻)
 *   edit    = 『修正』を押した計画のしるし(アプリが直し画面を開いたら空)
 *   items   = アプリが知らせてきた向こう数日の計画(1行 = しるし・日付・時刻・名前・目標・状態・その時刻)
 *   reminds = アプリが知らせてきた知らせの並び(1行 = 番号・鳴らす時刻(ミリ秒)・しるし・題・文)
 *   sel     = ウィジェットの矢印で選んだ計画のしるし
 * 操作は go(これから)・mid(途中)・done(達成)。欄の区切りはタブ、行の区切りは改行。
 */
public final class PlanState {
    static final String GO = "go";
    static final String MID = "mid";
    static final String DONE = "done";

    private static final String OPS = "ops";
    private static final String EDIT = "edit";
    private static final String ITEMS = "items";
    private static final String REMINDS = "reminds";
    private static final String SEL = "sel";

    private PlanState() {}

    /** 計画の1日分。st は ""・go・mid・done、at はその時刻(HH:MM) */
    public static final class Item {
        public final String key;
        public final String date;
        public final String time;
        public final String name;
        public final String goal;
        public String st;
        public String at;

        Item(String[] a) {
            key = a[0];
            date = a[1];
            time = a[2];
            name = a[3];
            goal = a[4];
            st = a[5];
            at = a[6];
        }
    }

    /** 知らせ1つ */
    public static final class Remind {
        public final int id;
        public final long at;
        public final String key;
        public final String title;
        public final String body;

        Remind(int id, long at, String key, String title, String body) {
            this.id = id;
            this.at = at;
            this.key = key;
            this.title = title;
            this.body = body;
        }
    }

    private static List<String[]> rows(String text, int cols) {
        List<String[]> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        for (String line : text.split("\n")) {
            String[] a = line.split("\t", -1);
            if (a.length >= cols && !a[0].isEmpty()) out.add(a);
        }
        return out;
    }

    static boolean validOp(String op) {
        return GO.equals(op) || MID.equals(op) || DONE.equals(op);
    }

    /** まだ記録に入れていない操作も重ねた、いまの計画の並び */
    public static List<Item> items(SeatState.Box b) {
        Map<String, Item> m = new LinkedHashMap<>();
        for (String[] a : rows(b.get(ITEMS), 7)) m.put(a[0], new Item(a));
        for (String[] a : rows(b.get(OPS), 3)) {
            Item i = m.get(a[0]);
            if (i == null || DONE.equals(i.st)) continue;
            i.st = a[1];
            i.at = a[2].length() >= 16 ? a[2].substring(11, 16) : "";
        }
        return new ArrayList<>(m.values());
    }

    public static Item find(SeatState.Box b, String key) {
        for (Item i : items(b)) if (i.key.equals(key)) return i;
        return null;
    }

    /** 押した操作を置く。達成ずみのもの、2回目の『これから』、同じ分の同じ操作は置かない → 置いたら true */
    public static synchronized boolean press(SeatState.Box b, String key, String op, String now) {
        if (key == null || key.isEmpty() || key.contains("\t") || key.contains("\n") || !validOp(op) || !SeatState.valid(now)) return false;
        String ops = b.get(OPS);
        for (String[] a : rows(ops, 3)) {
            if (!a[0].equals(key)) continue;
            if (DONE.equals(a[1]) || (a[1].equals(op) && (GO.equals(op) || a[2].equals(now)))) return false;
        }
        Item i = find(b, key);
        if (i != null && (DONE.equals(i.st) || (GO.equals(op) && GO.equals(i.st)))) return false;
        String line = key + "\t" + op + "\t" + now;
        if (!b.put(OPS, ops.isEmpty() ? line : ops + "\n" + line)) return false;
        if (!GO.equals(op)) b.put(SEL, "");
        return true;
    }

    /** アプリが記録に入れるために読む(まだ消さない) */
    public static String ops(SeatState.Box b) {
        return b.get(OPS);
    }

    public static String edit(SeatState.Box b) {
        return b.get(EDIT);
    }

    public static void askEdit(SeatState.Box b, String key) {
        b.put(EDIT, key == null ? "" : key);
    }

    /** アプリが記録に入れ終わった。渡した分だけ消し、その間に押した分は残す */
    public static synchronized void ack(SeatState.Box b, String ops, String edit) {
        String now = b.get(OPS);
        if (ops != null && !ops.isEmpty()) {
            if (now.equals(ops)) b.put(OPS, "");
            else if (now.startsWith(ops + "\n")) b.put(OPS, now.substring(ops.length() + 1));
        }
        if (edit != null && !edit.isEmpty() && edit.equals(b.get(EDIT))) b.put(EDIT, "");
    }

    /** アプリが計画と知らせを知らせた */
    public static synchronized void report(SeatState.Box b, String items, String reminds) {
        b.put(ITEMS, items == null ? "" : items);
        b.put(REMINDS, reminds == null ? "" : reminds);
    }

    /** これから鳴らす知らせ */
    public static List<Remind> reminds(SeatState.Box b, long now) {
        List<Remind> out = new ArrayList<>();
        for (String[] a : rows(b.get(REMINDS), 5)) {
            try {
                Remind r = new Remind(Integer.parseInt(a[0]), Long.parseLong(a[1]), a[2], a[3], a[4]);
                if (r.at > now) out.add(r);
            } catch (NumberFormatException e) {
                // 読めない行は飛ばす
            }
        }
        return out;
    }

    /** その番号の知らせ。もう始めた・終えた計画なら null */
    public static Remind due(SeatState.Box b, int id) {
        for (Remind r : reminds(b, Long.MIN_VALUE)) {
            if (r.id != id) continue;
            Item i = find(b, r.key);
            return i != null && !i.st.isEmpty() ? null : r;
        }
        return null;
    }

    /** その日のまだの計画。始めたもの→まだのもの→途中のもの の順(同じなら時刻の順) */
    private static List<Item> left(SeatState.Box b, String today) {
        List<Item> out = new ArrayList<>();
        for (String st : new String[] {GO, "", MID}) for (Item i : items(b)) if (i.date.equals(today) && i.st.equals(st)) out.add(i);
        return out;
    }

    /** ウィジェットに出す計画。無ければ null */
    public static Item shown(SeatState.Box b, String today) {
        List<Item> l = left(b, today);
        String sel = b.get(SEL);
        for (Item i : l) if (i.key.equals(sel)) return i;
        return l.isEmpty() ? null : l.get(0);
    }

    /** 矢印: 次のまだの計画へ */
    public static void next(SeatState.Box b, String today) {
        List<Item> l = left(b, today);
        Item now = shown(b, today);
        for (int i = 0; i < l.size(); i++) {
            if (!l.get(i).key.equals(now.key)) continue;
            b.put(SEL, l.get((i + 1) % l.size()).key);
            return;
        }
    }

    /** その日の計画の数 {終えた数, 全部} */
    public static int[] count(SeatState.Box b, String today) {
        int ok = 0;
        int n = 0;
        for (Item i : items(b)) {
            if (!i.date.equals(today)) continue;
            n++;
            if (DONE.equals(i.st)) ok++;
        }
        return new int[] {ok, n};
    }
}
