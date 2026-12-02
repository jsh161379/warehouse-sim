package com.warehouse.planning;

import com.warehouse.core.Position;
import com.warehouse.core.Warehouse;

import java.util.List;

/**
 * 경로 계획 전략.
 *
 * <p>구현체를 갈아끼우며 성능을 비교하는 것이 이 프로젝트의 목적이므로
 * 인터페이스로 분리했다(전략 패턴).
 */
public interface PathPlanner {

    /**
     * 경로를 계획한다.
     *
     * @param warehouse 격자 맵
     * @param robotId   계획 대상 로봇 id
     * @param start     출발 칸
     * @param goal      목표 칸
     * @param startTick 출발 시각
     * @param table     시공간 예약 테이블(충돌을 고려하지 않는 구현체는 무시해도 된다)
     * @return 현재 위치를 제외하고 앞으로 밟을 칸들의 순서. 실패 시 빈 리스트.
     */
    List<Position> plan(Warehouse warehouse, int robotId,
                        Position start, Position goal,
                        int startTick, ReservationTable table);

    /** 통계와 UI 표시에 쓰는 이름. */
    String name();

    /** 이 구현체가 시공간 예약을 사용하는지. 엔진이 예약 등록 여부를 판단한다. */
    boolean usesReservations();
}
