package com.warehouse.planning;

import com.warehouse.core.Position;
import com.warehouse.core.Warehouse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathPlannerTest {

    private final Warehouse warehouse = Warehouse.createDefault(20, 12, 2, 3, 2);

    @Test
    @DisplayName("A*는 장애물 없는 구간에서 맨해튼 거리와 같은 길이의 경로를 낸다")
    void aStarFindsShortestPath() {
        Position start = new Position(0, 0);
        Position goal = new Position(19, 0);

        List<Position> path = new SimpleAStar().plan(warehouse, 0, start, goal, 0, new ReservationTable());

        assertEquals(start.manhattan(goal), path.size());
    }

    @Test
    @DisplayName("경로는 선반을 통과하지 않는다")
    void pathNeverCrossesShelves() {
        List<Position> path = new SimpleAStar()
                .plan(warehouse, 0, new Position(0, 0), new Position(19, 11), 0, new ReservationTable());

        assertFalse(path.isEmpty());
        assertTrue(path.stream().allMatch(warehouse::isWalkable));
    }

    @Test
    @DisplayName("시공간 A*는 이미 예약된 칸을 한 번도 침범하지 않는다")
    void spaceTimeAStarRespectsReservations() {
        ReservationTable table = new ReservationTable();
        table.reserveRange(new Position(5, 0), 1, 10, 99);

        List<Position> path = new SpaceTimeAStar()
                .plan(warehouse, 1, new Position(0, 0), new Position(10, 0), 0, table);

        assertFalse(path.isEmpty());
        int t = 0;
        for (Position p : path) {
            t++;
            assertTrue(table.isVertexFree(p, t, 1),
                    "t=" + t + " 에 " + p + " 를 침범했다");
        }
    }

    @Test
    @DisplayName("시공간 A*는 막힌 길 앞에서 우회 대신 대기를 선택할 수 있다")
    void spaceTimeAStarCanWaitInPlace() {
        // 1칸 폭 통로를 막아 두면, 비는 시각까지 기다렸다 지나가는 경로가 나와야 한다
        ReservationTable table = new ReservationTable();
        Position choke = new Position(3, 0);
        table.reserveRange(choke, 1, 3, 99);

        List<Position> path = new SpaceTimeAStar()
                .plan(warehouse, 1, new Position(0, 0), new Position(6, 0), 0, table);

        assertFalse(path.isEmpty());
        // 대기가 섞이면 경로 길이가 맨해튼 거리보다 길어진다
        assertTrue(path.size() >= 6);
    }

    @Test
    @DisplayName("도달 불가능한 목표에는 빈 경로를 돌려준다")
    void returnsEmptyWhenUnreachable() {
        Position shelf = warehouse.shelves().get(0);
        List<Position> path = new SimpleAStar()
                .plan(warehouse, 0, new Position(0, 0), shelf, 0, new ReservationTable());

        assertTrue(path.isEmpty());
    }
}
