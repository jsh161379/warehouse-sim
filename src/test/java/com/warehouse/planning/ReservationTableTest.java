package com.warehouse.planning;

import com.warehouse.core.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationTableTest {

    private final ReservationTable table = new ReservationTable();

    @Test
    @DisplayName("예약한 칸은 다른 로봇에게 점유된 것으로 보인다")
    void reservedCellIsBlockedForOthers() {
        Position p = new Position(3, 4);
        table.reserve(p, 5, 1);

        assertFalse(table.isVertexFree(p, 5, 2));
        assertTrue(table.isVertexFree(p, 5, 1), "자기 예약은 충돌이 아니다");
        assertTrue(table.isVertexFree(p, 6, 2), "다른 시각은 비어 있다");
    }

    @Test
    @DisplayName("서로의 칸을 맞바꾸는 이동은 간선 충돌로 막힌다")
    void detectsEdgeSwapConflict() {
        Position a = new Position(1, 0);
        Position b = new Position(2, 0);

        // 로봇 1이 t=0 에 b, t=1 에 a 로 간다
        table.reserve(b, 0, 1);
        table.reserve(a, 1, 1);

        // 로봇 2가 t=0 a -> t=1 b 로 가려 하면 둘은 서로를 통과하게 된다
        assertFalse(table.isEdgeFree(a, b, 0, 2));
    }

    @Test
    @DisplayName("같은 방향으로 따라가는 이동은 간선 충돌이 아니다")
    void followingIsNotEdgeConflict() {
        Position a = new Position(1, 0);
        Position b = new Position(2, 0);
        Position c = new Position(3, 0);

        // 로봇 1이 b -> c 로 앞서 간다
        table.reserve(b, 0, 1);
        table.reserve(c, 1, 1);

        // 로봇 2가 뒤따라 a -> b 로 들어가는 것은 허용된다
        assertTrue(table.isEdgeFree(a, b, 0, 2));
    }

    @Test
    @DisplayName("특정 로봇의 예약만 선택적으로 지워진다")
    void clearRobotRemovesOnlyThatRobot() {
        Position a = new Position(1, 1);
        Position b = new Position(2, 2);
        table.reserveRange(a, 0, 5, 7);
        table.reserveRange(b, 0, 5, 9);

        table.clearRobot(7);

        assertTrue(table.isVertexFree(a, 3, 9), "7번 예약은 사라져야 한다");
        assertFalse(table.isVertexFree(b, 3, 7), "9번 예약은 남아야 한다");
    }

    @Test
    @DisplayName("지난 시각의 예약은 정리된다")
    void pruneRemovesPastReservations() {
        Position p = new Position(1, 1);
        table.reserveRange(p, 0, 10, 1);

        table.pruneBefore(5);

        assertTrue(table.isVertexFree(p, 3, 2), "지난 예약은 정리된다");
        assertFalse(table.isVertexFree(p, 7, 2), "미래 예약은 남는다");
    }
}
