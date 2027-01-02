package com.gitwallaby.accomplish;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * ウィジェット『過去問』の決まり(Android を知らない部品)。置き場には、ページ(部品 PastBridge)が作った要約の文字だけを置く。
 * 要約は1行1件・欄の区切りはタブ。
 *   h 起案済み 論証済み 合計
 *   r 科目 数 通 マス(「年度:印」を , でつなぐ。印 0=まだ 1=起案 2=論証 3=両方)
 *   p 日付 計画のあるマス(「何行目.何マス目」を , でつなぐ)
 * 数は数えない。読めない行とマスは飛ばす。
 */
public final class PastState {
    /** 1行に並べるマスの数。多い科目は次の行に続ける */
    static final int COLS = 10;

    private static final String TEXT = "text";

    private PastState() {}

    public static final class Cell {
        public final String label;
        /** 0=まだ 1=起案 2=論証 3=両方 */
        public final int mark;
        public final boolean plan;

        Cell(String label, int mark, boolean plan) {
            this.label = label;
            this.mark = mark;
            this.plan = plan;
        }
    }

    public static final class Row {
        public final String name;
        public final String count;
        public final List<Cell> cells = new ArrayList<>();

        Row(String name, String count) {
            this.name = name;
            this.count = count;
        }
    }

    public static final class Sheet {
        public final String[] head = { "", "", "" };
        public final List<Row> rows = new ArrayList<>();
    }

    /** アプリが要約を渡した。変わったときだけ true */
    public static boolean report(SeatState.Box b, String text) {
        String t = text == null ? "" : text;
        return !t.equals(b.get(TEXT)) && b.put(TEXT, t);
    }

    /** その日(YYYY-MM-DD)に出す中身。まだ渡されていなければ行が無い */
    public static Sheet sheet(SeatState.Box b, String today) {
        Sheet s = new Sheet();
        List<String[]> rows = new ArrayList<>();
        Set<String> plan = new HashSet<>();
        for (String line : b.get(TEXT).split("\n")) {
            String[] a = line.split("\t", -1);
            if ("h".equals(a[0]) && a.length >= 4) System.arraycopy(a, 1, s.head, 0, 3);
            else if ("r".equals(a[0]) && a.length >= 5) rows.add(a);
            else if ("p".equals(a[0]) && a.length >= 3 && a[1].equals(today)) for (String k : a[2].split(",")) plan.add(k);
        }
        for (int i = 0; i < rows.size(); i++) {
            String[] a = rows.get(i);
            Row r = new Row(a[1], a[3].isEmpty() ? a[2] : a[2] + " " + a[3]);
            s.rows.add(r);
            String[] cells = a[4].split(",");
            for (int j = 0; j < cells.length; j++) {
                int at = cells[j].lastIndexOf(':');
                if (at < 1 || !cells[j].substring(at + 1).matches("[0-3]")) continue;
                if (r.cells.size() == COLS) s.rows.add(r = new Row("", ""));
                r.cells.add(new Cell(cells[j].substring(0, at), cells[j].charAt(at + 1) - '0', plan.contains(i + "." + j)));
            }
        }
        return s;
    }
}
