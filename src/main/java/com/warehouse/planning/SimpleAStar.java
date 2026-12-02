package com.warehouse.planning;

import com.warehouse.core.Position;
import com.warehouse.core.Warehouse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * 비교 기준(baseline)이 되는 단일 로봇 A*.
 *
 * <p>다른 로봇의 존재를 전혀 고려하지 않고 정적 격자 위에서만 최단 경로를 찾는다.
 * 따라서 실행 단계에서 앞 칸이 막혀 있으면 멈춰 기다릴 수밖에 없고,
 * 폭이 1칸인 통로에서 두 로봇이 마주 보면 서로 비켜 주지 못해 교착이 발생한다.
 * 이 구현의 한계를 수치로 드러내는 것이 시공간 예약 방식을 도입하는 근거가 된다.
 *
 * <p>시간복잡도는 O(E log V). 열린 목록을 우선순위 큐로 관리한다.
 */
public final class SimpleAStar implements PathPlanner {

    private static final int[][] DIRECTIONS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    @Override
    public List<Position> plan(Warehouse warehouse, int robotId,
                               Position start, Position goal,
                               int startTick, ReservationTable table) {
        if (start.equals(goal)) {
            return List.of();
        }

        Map<Position, Position> cameFrom = new HashMap<>();
        Map<Position, Integer> gScore = new HashMap<>();
        Set<Position> closed = new HashSet<>();

        PriorityQueue<Node> open = new PriorityQueue<>();
        gScore.put(start, 0);
        open.add(new Node(start, 0, start.manhattan(goal)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            if (current.position.equals(goal)) {
                return reconstruct(cameFrom, goal);
            }
            if (!closed.add(current.position)) {
                continue;
            }

            for (int[] d : DIRECTIONS) {
                Position next = current.position.step(d[0], d[1]);
                if (!warehouse.isWalkable(next) || closed.contains(next)) {
                    continue;
                }
                int tentativeG = current.g + 1;
                Integer known = gScore.get(next);
                if (known == null || tentativeG < known) {
                    gScore.put(next, tentativeG);
                    cameFrom.put(next, current.position);
                    open.add(new Node(next, tentativeG, tentativeG + next.manhattan(goal)));
                }
            }
        }
        return List.of();
    }

    private List<Position> reconstruct(Map<Position, Position> cameFrom, Position goal) {
        List<Position> path = new ArrayList<>();
        Position cursor = goal;
        while (cameFrom.containsKey(cursor)) {
            path.add(cursor);
            cursor = cameFrom.get(cursor);
        }
        Collections.reverse(path);
        return path;
    }

    @Override
    public String name() {
        return "단순 A* (충돌 미고려)";
    }

    @Override
    public boolean usesReservations() {
        return false;
    }

    private record Node(Position position, int g, int f) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            int byF = Integer.compare(f, other.f);
            return byF != 0 ? byF : Integer.compare(other.g, g);
        }
    }
}
