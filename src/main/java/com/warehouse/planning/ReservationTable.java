package com.warehouse.planning;

import com.warehouse.core.Position;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 시공간 예약 테이블.
 *
 * <p>이 프로젝트의 핵심 자료구조다. 단일 로봇 A*는 "어느 칸을 지날지"만 알면 되지만,
 * 여러 대가 동시에 움직이면 "언제 그 칸에 있을지"까지 맞춰야 충돌을 피할 수 있다.
 * 그래서 격자 좌표가 아니라 (x, y, t) 를 예약 단위로 삼는다.
 *
 * <p>검사해야 하는 충돌은 두 종류다.
 * <ul>
 *   <li><b>정점 충돌</b> — 같은 시각에 두 로봇이 같은 칸에 있는 경우.</li>
 *   <li><b>간선 충돌</b> — 두 로봇이 서로의 칸으로 맞바꿔 들어가는 경우.
 *       각자의 칸은 겹치지 않지만 실제로는 정면으로 지나쳐 가므로 충돌이다.</li>
 * </ul>
 *
 * <h2>자료구조 설계</h2>
 * <p>조회는 시각별 해시맵({@code byTime})으로 평균 O(1)에 처리한다. 문제는 삭제였다.
 * 재계획할 때마다 그 로봇의 기존 예약을 전부 지워야 하는데, 처음에는 테이블 전체를
 * 순회하며 소유자가 일치하는 항목을 지웠다. 로봇 수가 늘자 이 삭제가
 * 전체 실행 시간을 지배했다. 로봇마다 자기가 예약한 (시각, 칸) 목록을 따로 들고 있는
 * 역인덱스({@code byRobot})를 추가해, 삭제를 테이블 크기 O(N)에서
 * 그 로봇의 예약 수 O(k)로 낮췄다.
 */
public final class ReservationTable {

    /** 시각 t -> (칸 -> 그 칸을 점유한 로봇 id) */
    private final Map<Integer, Map<Position, Integer>> byTime = new HashMap<>();

    /** 로봇 id -> 그 로봇이 예약한 (시각, 칸) 목록. 삭제를 O(k)로 만들기 위한 역인덱스. */
    private final Map<Integer, List<Slot>> byRobot = new HashMap<>();

    public void clear() {
        byTime.clear();
        byRobot.clear();
    }

    /** 해당 시각 그 칸이 비어 있는지. 자기 자신의 예약은 충돌로 보지 않는다. */
    public boolean isVertexFree(Position p, int time, int robotId) {
        Map<Position, Integer> slice = byTime.get(time);
        if (slice == null) {
            return true;
        }
        Integer owner = slice.get(p);
        return owner == null || owner == robotId;
    }

    /**
     * {@code from} 에서 {@code to} 로 {@code time} -> {@code time + 1} 이동이 간선 충돌인지.
     *
     * <p>{@code to} 에 있던 로봇이 다음 시각에 {@code from} 으로 오려 한다면
     * 두 로봇은 서로를 통과하게 되므로 막아야 한다.
     */
    public boolean isEdgeFree(Position from, Position to, int time, int robotId) {
        Map<Position, Integer> now = byTime.get(time);
        Map<Position, Integer> next = byTime.get(time + 1);
        if (now == null || next == null) {
            return true;
        }
        Integer occupantOfTarget = now.get(to);
        if (occupantOfTarget == null || occupantOfTarget == robotId) {
            return true;
        }
        return !occupantOfTarget.equals(next.get(from));
    }

    /** 한 칸을 한 시각 동안 예약한다. */
    public void reserve(Position p, int time, int robotId) {
        byTime.computeIfAbsent(time, k -> new HashMap<>()).put(p, robotId);
        byRobot.computeIfAbsent(robotId, k -> new ArrayList<>()).add(new Slot(time, p));
    }

    /** 한 칸을 [fromTime, toTime] 구간 동안 예약한다. 집기/하역으로 머무는 시간에 쓴다. */
    public void reserveRange(Position p, int fromTime, int toTime, int robotId) {
        for (int t = fromTime; t <= toTime; t++) {
            reserve(p, t, robotId);
        }
    }

    /**
     * 특정 로봇의 모든 예약을 지운다. 재계획 전에 호출해 자기 예약과 충돌하지 않게 한다.
     * 역인덱스를 쓰므로 그 로봇의 예약 수에만 비례한다.
     */
    public void clearRobot(int robotId) {
        List<Slot> slots = byRobot.remove(robotId);
        if (slots == null) {
            return;
        }
        for (Slot slot : slots) {
            Map<Position, Integer> slice = byTime.get(slot.time);
            if (slice == null) {
                continue;
            }
            Integer owner = slice.get(slot.position);
            if (owner != null && owner == robotId) {
                slice.remove(slot.position);
            }
            if (slice.isEmpty()) {
                byTime.remove(slot.time);
            }
        }
    }

    /** {@code tick} 이전 시각의 예약을 버린다. 시뮬레이션이 진행되며 주기적으로 호출한다. */
    public void pruneBefore(int tick) {
        byTime.keySet().removeIf(t -> t < tick);
        for (List<Slot> slots : byRobot.values()) {
            slots.removeIf(slot -> slot.time < tick);
        }
        byRobot.values().removeIf(List::isEmpty);
    }

    public int size() {
        int total = 0;
        for (Map<Position, Integer> slice : byTime.values()) {
            total += slice.size();
        }
        return total;
    }

    /** 역인덱스의 한 항목: 어느 시각에 어느 칸을 잡아 두었는가. */
    private record Slot(int time, Position position) {
    }
}
