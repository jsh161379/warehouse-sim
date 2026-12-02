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
 * 시공간 A* (Space-Time A*).
 *
 * <p>이 프로젝트의 핵심 알고리즘이다. 탐색 상태를 격자 좌표 (x, y) 가 아니라
 * 시각을 포함한 (x, y, t) 로 확장하고, {@link ReservationTable} 에 이미 등록된
 * 다른 로봇의 점유를 제약으로 삼아 경로를 찾는다.
 *
 * <p>단일 로봇 A*와 결정적으로 다른 점이 두 가지 있다.
 * <ul>
 *   <li><b>제자리 대기가 하나의 행동이다.</b> 이웃 칸 4개에 더해 "그 자리에 머무르기"를
 *       간선으로 둔다. 덕분에 앞 로봇이 지나갈 때까지 한두 틱 기다렸다가
 *       최단 경로를 그대로 쓰는 선택이 가능해진다. 우회가 유일한 답이 아니게 된다.</li>
 *   <li><b>같은 칸이라도 시각이 다르면 다른 상태다.</b> 그래서 한 칸을 여러 번 방문할 수 있고,
 *       닫힌 목록도 칸이 아니라 (칸, 시각) 단위로 관리해야 한다.</li>
 * </ul>
 *
 * <p>로봇들은 우선순위에 따라 차례대로 계획하며(prioritized planning), 먼저 계획한
 * 로봇의 경로가 뒤에 계획하는 로봇의 제약이 된다. 완전한 최적해를 보장하지는 않지만
 * 로봇 수에 선형으로 확장되어 실시간 시뮬레이션에 적합하다.
 */
public final class SpaceTimeAStar implements PathPlanner {

    private static final int[][] DIRECTIONS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    /** 목표 도착 후 이 틱 수만큼 머물 수 있어야 경로로 인정한다(집기/하역 중 점유). */
    private final int goalHoldTicks;

    /** 탐색 시간 상한의 여유분. 맨해튼 거리에 이 값을 더한 시각까지만 탐색한다. */
    private final int timeSlack;

    /** 노드 전개 상한. 혼잡 시 탐색이 폭발하는 것을 막는 안전장치다. */
    private final int maxExpansions;

    public SpaceTimeAStar() {
        this(4, 48, 20_000);
    }

    public SpaceTimeAStar(int goalHoldTicks, int timeSlack, int maxExpansions) {
        this.goalHoldTicks = goalHoldTicks;
        this.timeSlack = timeSlack;
        this.maxExpansions = maxExpansions;
    }

    @Override
    public List<Position> plan(Warehouse warehouse, int robotId,
                               Position start, Position goal,
                               int startTick, ReservationTable table) {
        if (start.equals(goal)) {
            return List.of();
        }

        int deadline = startTick + start.manhattan(goal) + timeSlack;

        Map<TimeNode, TimeNode> cameFrom = new HashMap<>();
        Set<TimeNode> closed = new HashSet<>();
        PriorityQueue<Entry> open = new PriorityQueue<>();

        TimeNode startNode = new TimeNode(start, startTick);
        open.add(new Entry(startNode, 0, start.manhattan(goal)));

        int expansions = 0;
        while (!open.isEmpty()) {
            if (++expansions > maxExpansions) {
                return List.of();
            }
            Entry current = open.poll();
            TimeNode node = current.node;

            if (!closed.add(node)) {
                continue;
            }
            if (node.position.equals(goal) && canHoldGoal(goal, node.time, robotId, table)) {
                return reconstruct(cameFrom, node);
            }
            if (node.time >= deadline) {
                continue;
            }

            int nextTime = node.time + 1;

            // 이웃 4칸 이동 + 제자리 대기(5번째 행동)
            for (int i = 0; i <= DIRECTIONS.length; i++) {
                Position next = (i == DIRECTIONS.length)
                        ? node.position
                        : node.position.step(DIRECTIONS[i][0], DIRECTIONS[i][1]);

                if (!warehouse.isWalkable(next)) {
                    continue;
                }
                if (!table.isVertexFree(next, nextTime, robotId)) {
                    continue;
                }
                if (!next.equals(node.position)
                        && !table.isEdgeFree(node.position, next, node.time, robotId)) {
                    continue;
                }

                TimeNode neighbour = new TimeNode(next, nextTime);
                if (closed.contains(neighbour)) {
                    continue;
                }
                int g = nextTime - startTick;
                cameFrom.putIfAbsent(neighbour, node);
                open.add(new Entry(neighbour, g, g + next.manhattan(goal)));
            }
        }
        return List.of();
    }

    /** 도착 직후 머무는 동안에도 그 칸이 비어 있는지 확인한다. */
    private boolean canHoldGoal(Position goal, int arrivalTime, int robotId, ReservationTable table) {
        for (int t = arrivalTime; t <= arrivalTime + goalHoldTicks; t++) {
            if (!table.isVertexFree(goal, t, robotId)) {
                return false;
            }
        }
        return true;
    }

    private List<Position> reconstruct(Map<TimeNode, TimeNode> cameFrom, TimeNode goalNode) {
        List<Position> path = new ArrayList<>();
        TimeNode cursor = goalNode;
        while (cameFrom.containsKey(cursor)) {
            path.add(cursor.position);
            cursor = cameFrom.get(cursor);
        }
        Collections.reverse(path);
        return path;
    }

    @Override
    public String name() {
        return "시공간 예약 A*";
    }

    @Override
    public boolean usesReservations() {
        return true;
    }

    /** 탐색 상태: 어느 칸에 언제 있는가. 같은 칸이라도 시각이 다르면 다른 상태다. */
    private record TimeNode(Position position, int time) {
    }

    private record Entry(TimeNode node, int g, int f) implements Comparable<Entry> {
        @Override
        public int compareTo(Entry other) {
            int byF = Integer.compare(f, other.f);
            return byF != 0 ? byF : Integer.compare(other.g, g);
        }
    }
}
