package com.warehouse.experiment;

import com.warehouse.alloc.Assignment;
import com.warehouse.alloc.GreedyAllocator;
import com.warehouse.alloc.HungarianAllocator;
import com.warehouse.core.Order;
import com.warehouse.core.Position;
import com.warehouse.core.Robot;
import com.warehouse.core.SimulationConfig;
import com.warehouse.core.SimulationEngine;
import com.warehouse.core.Warehouse;
import com.warehouse.planning.PathPlanner;
import com.warehouse.planning.ReservationTable;
import com.warehouse.planning.SimpleAStar;
import com.warehouse.planning.SpaceTimeAStar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 외부 의존성 없이 돌아가는 정합성 검증기.
 *
 * <p>시뮬레이터가 "그럴듯하게 움직이는 것"과 "규칙을 실제로 지키는 것"은 다르다.
 * 눈으로 보면 잘 도는 것 같아도 한 틱에 두 로봇이 같은 칸을 차지하는 일이 생길 수 있어서,
 * 전 구간에 걸쳐 불변식을 직접 확인한다.
 *
 * <p>실행: {@code java -cp build com.warehouse.experiment.IntegrityCheck}
 */
public final class IntegrityCheck {

    private int passed = 0;
    private int failed = 0;

    public static void main(String[] args) {
        IntegrityCheck check = new IntegrityCheck();
        check.checkAStarShortestPath();
        check.checkAStarAvoidsShelves();
        check.checkReservationTableIndex();
        check.checkSpaceTimeRespectsReservations();
        check.checkHungarianMatchesBruteForce();
        check.checkNoCollisionsDuringRun(new SpaceTimeAStar());
        check.checkNoCollisionsDuringRun(new SimpleAStar());
        check.checkOrdersEventuallyComplete();
        check.summary();
    }

    // ------------------------------------------------------------ 검증 항목

    /** A*가 장애물 없는 구간에서 맨해튼 거리와 같은 길이의 경로를 내는지. */
    private void checkAStarShortestPath() {
        Warehouse w = Warehouse.createDefault(20, 12, 2, 3, 2);
        Position start = new Position(0, 0);
        Position goal = new Position(19, 0); // 최상단은 외곽 통로라 뚫려 있다
        List<Position> path = new SimpleAStar().plan(w, 0, start, goal, 0, new ReservationTable());
        expect("A* 최단 경로 길이", path.size() == start.manhattan(goal),
                "기대 " + start.manhattan(goal) + ", 실제 " + path.size());
    }

    /** A*가 선반을 통과하지 않는지. */
    private void checkAStarAvoidsShelves() {
        Warehouse w = Warehouse.createDefault(30, 20, 2, 4, 3);
        List<Position> path = new SimpleAStar()
                .plan(w, 0, new Position(0, 0), new Position(29, 19), 0, new ReservationTable());
        boolean clean = !path.isEmpty() && path.stream().allMatch(w::isWalkable);
        expect("A* 선반 회피", clean, "경로에 통행 불가 칸 포함");
    }

    /** 역인덱스를 쓰는 삭제가 정확한지. 특정 로봇 예약만 지워지고 나머지는 남아야 한다. */
    private void checkReservationTableIndex() {
        ReservationTable table = new ReservationTable();
        Position a = new Position(1, 1);
        Position b = new Position(2, 2);
        table.reserveRange(a, 0, 5, 7);
        table.reserveRange(b, 0, 5, 9);

        boolean beforeOk = !table.isVertexFree(a, 3, 9) && !table.isVertexFree(b, 3, 7);
        table.clearRobot(7);
        boolean afterOk = table.isVertexFree(a, 3, 9) && !table.isVertexFree(b, 3, 7);

        expect("예약 테이블 선택적 삭제", beforeOk && afterOk,
                "beforeOk=" + beforeOk + " afterOk=" + afterOk);
    }

    /** 시공간 A*가 이미 예약된 칸을 침범하지 않고, 필요하면 대기하는지. */
    private void checkSpaceTimeRespectsReservations() {
        Warehouse w = Warehouse.createDefault(20, 12, 2, 3, 2);
        ReservationTable table = new ReservationTable();

        // 최상단 통로 (5,0) 을 t=1..10 구간 동안 다른 로봇이 점유한다고 가정
        table.reserveRange(new Position(5, 0), 1, 10, 99);

        List<Position> path = new SpaceTimeAStar()
                .plan(w, 1, new Position(0, 0), new Position(10, 0), 0, table);

        boolean respected = true;
        int t = 0;
        for (Position p : path) {
            t++;
            if (!table.isVertexFree(p, t, 1)) {
                respected = false;
                break;
            }
        }
        expect("시공간 A* 예약 준수", !path.isEmpty() && respected,
                "path=" + path.size() + " respected=" + respected);
    }

    /** 헝가리안 배정이 작은 사례에서 완전탐색과 같은 최소 비용을 내는지. */
    private void checkHungarianMatchesBruteForce() {
        Random random = new Random(7);
        boolean allMatch = true;
        StringBuilder detail = new StringBuilder();

        for (int trial = 0; trial < 30 && allMatch; trial++) {
            int n = 2 + random.nextInt(5); // 로봇 2~6대
            int m = n + random.nextInt(3); // 주문은 같거나 더 많음

            List<Robot> robots = new ArrayList<>();
            List<Order> orders = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                robots.add(new Robot(i, new Position(random.nextInt(40), random.nextInt(24))));
            }
            for (int j = 0; j < m; j++) {
                Position access = new Position(random.nextInt(40), random.nextInt(24));
                orders.add(new Order(j, access, access, access, 0));
            }

            List<Assignment> result = new HungarianAllocator().assign(robots, orders);
            int hungarianCost = result.stream()
                    .mapToInt(a -> a.robot().position().manhattan(a.order().accessPoint()))
                    .sum();
            int bruteCost = bruteForceMinCost(robots, orders);

            if (hungarianCost != bruteCost || result.size() != n) {
                allMatch = false;
                detail.append("n=").append(n).append(" m=").append(m)
                        .append(" hungarian=").append(hungarianCost)
                        .append(" brute=").append(bruteCost)
                        .append(" assigned=").append(result.size());
            }
        }
        expect("헝가리안 = 완전탐색 최적해", allMatch, detail.toString());
    }

    private int bruteForceMinCost(List<Robot> robots, List<Order> orders) {
        int[] best = {Integer.MAX_VALUE};
        permute(robots, orders, 0, new boolean[orders.size()], 0, best);
        return best[0];
    }

    private void permute(List<Robot> robots, List<Order> orders, int robotIndex,
                         boolean[] used, int costSoFar, int[] best) {
        if (costSoFar >= best[0]) {
            return;
        }
        if (robotIndex == robots.size()) {
            best[0] = costSoFar;
            return;
        }
        for (int j = 0; j < orders.size(); j++) {
            if (used[j]) {
                continue;
            }
            used[j] = true;
            int cost = robots.get(robotIndex).position().manhattan(orders.get(j).accessPoint());
            permute(robots, orders, robotIndex + 1, used, costSoFar + cost, best);
            used[j] = false;
        }
    }

    /**
     * 가장 중요한 불변식. 실행 전 구간에서 두 로봇이 같은 칸을 차지하거나
     * 서로의 칸을 맞바꾸는 일이 없어야 한다.
     */
    private void checkNoCollisionsDuringRun(PathPlanner planner) {
        SimulationConfig config = new SimulationConfig();
        config.robotCount = 20;
        config.saturatedBacklog = 50;
        config.warmupTicks = 0;

        SimulationEngine engine = new SimulationEngine(config, planner, new GreedyAllocator());

        Map<Integer, Position> previous = snapshot(engine);
        int overlapTicks = 0;
        int swapTicks = 0;

        for (int tick = 0; tick < 1200; tick++) {
            engine.step();
            Map<Integer, Position> current = snapshot(engine);

            Set<Position> seen = new HashSet<>();
            for (Position p : current.values()) {
                if (!seen.add(p)) {
                    overlapTicks++;
                    break;
                }
            }

            for (Map.Entry<Integer, Position> e : current.entrySet()) {
                Position from = previous.get(e.getKey());
                Position to = e.getValue();
                if (from == null || from.equals(to)) {
                    continue;
                }
                for (Map.Entry<Integer, Position> other : current.entrySet()) {
                    if (other.getKey().equals(e.getKey())) {
                        continue;
                    }
                    if (other.getValue().equals(from) && to.equals(previous.get(other.getKey()))) {
                        swapTicks++;
                        break;
                    }
                }
            }
            previous = current;
        }

        expect("충돌 없음 (" + planner.name() + ")",
                overlapTicks == 0 && swapTicks == 0,
                "같은 칸 중복 " + overlapTicks + "틱, 자리 맞바꿈 " + swapTicks + "건");
    }

    private Map<Integer, Position> snapshot(SimulationEngine engine) {
        Map<Integer, Position> map = new HashMap<>();
        for (Robot robot : engine.robots()) {
            map.put(robot.id(), robot.position());
        }
        return map;
    }

    /** 주문이 실제로 완료되는지. 교착으로 전부 멈추면 0건이 된다. */
    private void checkOrdersEventuallyComplete() {
        SimulationConfig config = new SimulationConfig();
        config.robotCount = 12;
        config.saturatedBacklog = 30;
        config.warmupTicks = 0;

        SimulationEngine engine = new SimulationEngine(config, new SpaceTimeAStar(), new HungarianAllocator());
        engine.run(1000);

        int completed = engine.completedOrders().size();
        expect("주문 완료 진행", completed > 50, "1000틱 동안 완료 " + completed + "건");
    }

    // ------------------------------------------------------------ 출력

    private void expect(String name, boolean condition, String detail) {
        if (condition) {
            passed++;
            System.out.println("  [통과] " + name);
        } else {
            failed++;
            System.out.println("  [실패] " + name + " -> " + detail);
        }
    }

    private void summary() {
        System.out.println();
        System.out.printf("정합성 검증: %d개 통과, %d개 실패%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
