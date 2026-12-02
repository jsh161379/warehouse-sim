package com.warehouse.core;

/**
 * 격자 좌표. 해시맵 키로 쓰이므로 record 로 선언해 equals/hashCode 를 자동 확보한다.
 */
public record Position(int x, int y) {

    /** A* 휴리스틱으로 쓰는 맨해튼 거리. 4방향 이동만 허용하므로 허용 가능(admissible)하다. */
    public int manhattan(Position other) {
        return Math.abs(x - other.x) + Math.abs(y - other.y);
    }

    public Position step(int dx, int dy) {
        return new Position(x + dx, y + dy);
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}
