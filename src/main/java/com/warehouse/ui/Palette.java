package com.warehouse.ui;

import javafx.scene.paint.Color;

/** UI 전반에서 쓰는 색 정의. 한 곳에 모아 두어 테마를 쉽게 바꾸도록 했다. */
public final class Palette {

    public static final Color BACKGROUND = Color.web("#11161d");
    public static final Color GRID_LINE = Color.web("#1e2630");
    public static final Color AISLE = Color.web("#161c24");
    public static final Color SHELF = Color.web("#33415c");
    public static final Color SHELF_TARGET = Color.web("#b08968");
    public static final Color STATION = Color.web("#2d6a4f");

    public static final Color ROBOT_IDLE = Color.web("#6c757d");
    public static final Color ROBOT_TO_SHELF = Color.web("#4cc9f0");
    public static final Color ROBOT_CARRYING = Color.web("#f4a261");
    public static final Color ROBOT_ACTING = Color.web("#ffd166");
    public static final Color ROBOT_BLOCKED = Color.web("#e63946");

    public static final Color PATH = Color.web("#4cc9f0");
    public static final Color SELECTED = Color.web("#ffffff");

    private Palette() {
    }

    /** 혼잡도 히트맵 색. 0에 가까우면 투명, 1에 가까우면 붉은색. */
    public static Color heat(double ratio) {
        double clamped = Math.max(0, Math.min(1, ratio));
        return Color.color(1.0, 0.25 + 0.4 * (1 - clamped), 0.2, 0.15 + 0.6 * clamped);
    }
}
