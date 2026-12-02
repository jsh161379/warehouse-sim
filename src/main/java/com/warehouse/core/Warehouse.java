package com.warehouse.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 창고 격자 맵.
 *
 * <p>Kiva 형 물류창고를 본떠, 선반 블록 사이에 1칸 폭 통로를 두고
 * 맨 아래 행에 피킹 스테이션을 배치한다. 로봇은 통로와 스테이션만 통행할 수 있고,
 * 선반은 장애물이다. 주문의 목표 지점은 선반 자체가 아니라
 * 그 선반에 인접한 통로 칸이 된다(실제 창고에서 로봇이 통로에 서서 집는 것과 같다).
 */
public final class Warehouse {

    private final int width;
    private final int height;
    private final CellType[][] grid;
    private final List<Position> shelves = new ArrayList<>();
    private final List<Position> stations = new ArrayList<>();

    private Warehouse(int width, int height) {
        this.width = width;
        this.height = height;
        this.grid = new CellType[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                grid[y][x] = CellType.AISLE;
            }
        }
    }

    /**
     * 기본 레이아웃을 생성한다.
     *
     * @param width        격자 가로 칸 수
     * @param height       격자 세로 칸 수
     * @param blockWidth   선반 블록의 가로 폭(칸)
     * @param blockHeight  선반 블록의 세로 높이(칸)
     * @param stationCount 하단에 배치할 피킹 스테이션 수
     */
    public static Warehouse createDefault(int width, int height,
                                          int blockWidth, int blockHeight,
                                          int stationCount) {
        Warehouse w = new Warehouse(width, height);

        // 상하 1행, 좌우 1열은 외곽 순환 통로로 비워 둔다.
        // 하단 2행은 스테이션 접근 통로로 확보한다.
        int topMargin = 1;
        int bottomMargin = 3;
        int sideMargin = 1;

        int y = topMargin;
        while (y + blockHeight <= height - bottomMargin) {
            int x = sideMargin;
            while (x + blockWidth <= width - sideMargin) {
                for (int dy = 0; dy < blockHeight; dy++) {
                    for (int dx = 0; dx < blockWidth; dx++) {
                        w.grid[y + dy][x + dx] = CellType.SHELF;
                        w.shelves.add(new Position(x + dx, y + dy));
                    }
                }
                x += blockWidth + 1; // 블록 사이 1칸 통로
            }
            y += blockHeight + 1;
        }

        // 피킹 스테이션을 맨 아래 행에 균등 배치한다.
        int lastRow = height - 1;
        int spacing = Math.max(1, width / (stationCount + 1));
        for (int i = 1; i <= stationCount; i++) {
            int sx = Math.min(width - 1, i * spacing);
            w.grid[lastRow][sx] = CellType.STATION;
            w.stations.add(new Position(sx, lastRow));
        }

        return w;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public CellType cellAt(int x, int y) {
        return grid[y][x];
    }

    public CellType cellAt(Position p) {
        return grid[p.y()][p.x()];
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public boolean inBounds(Position p) {
        return inBounds(p.x(), p.y());
    }

    /** 로봇이 통행할 수 있는 칸인지. 선반만 막혀 있다. */
    public boolean isWalkable(Position p) {
        return inBounds(p) && grid[p.y()][p.x()] != CellType.SHELF;
    }

    public List<Position> shelves() {
        return shelves;
    }

    public List<Position> stations() {
        return stations;
    }

    /**
     * 선반에 인접한 통행 가능 칸들을 돌려준다.
     * 주문이 들어오면 이 중 한 곳이 로봇의 실제 목표 지점이 된다.
     */
    public List<Position> accessPointsOf(Position shelf) {
        List<Position> result = new ArrayList<>(4);
        int[][] deltas = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int[] d : deltas) {
            Position candidate = shelf.step(d[0], d[1]);
            if (isWalkable(candidate)) {
                result.add(candidate);
            }
        }
        return result;
    }

    /** 통행 가능한 모든 칸. 로봇 초기 배치에 쓴다. */
    public List<Position> walkableCells() {
        List<Position> result = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (grid[y][x] != CellType.SHELF) {
                    result.add(new Position(x, y));
                }
            }
        }
        return result;
    }
}
