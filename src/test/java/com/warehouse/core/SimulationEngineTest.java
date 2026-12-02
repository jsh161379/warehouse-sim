package com.warehouse.core;

import com.warehouse.alloc.GreedyAllocator;
import com.warehouse.planning.SimpleAStar;
import com.warehouse.planning.SpaceTimeAStar;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationEngineTest {

    private SimulationConfig config(int robots) {
        SimulationConfig config = new SimulationConfig();
        config.robotCount = robots;
        config.saturatedBacklog = 50;
        config.warmupTicks = 0;
        return config;
    }

    @Test
    @DisplayName("실행 전 구간에서 두 로봇이 같은 칸을 차지하지 않는다")
    void robotsNeverOverlap() {
        SimulationEngine engine = new SimulationEngine(
                config(20), new SpaceTimeAStar(), new GreedyAllocator());

        for (int tick = 0; tick < 800; tick++) {
            engine.step();
            Set<Position> occupied = new HashSet<>();
            for (Robot robot : engine.robots()) {
                assertTrue(occupied.add(robot.position()),
                        "tick " + engine.tick() + " 에 " + robot.position() + " 가 중복 점유됐다");
            }
        }
    }

    @Test
    @DisplayName("두 로봇이 서로의 칸을 맞바꾸지 않는다")
    void robotsNeverSwapPositions() {
        SimulationEngine engine = new SimulationEngine(
                config(20), new SpaceTimeAStar(), new GreedyAllocator());

        Map<Integer, Position> previous = positions(engine);
        for (int tick = 0; tick < 800; tick++) {
            engine.step();
            Map<Integer, Position> current = positions(engine);

            for (Map.Entry<Integer, Position> entry : current.entrySet()) {
                Position from = previous.get(entry.getKey());
                Position to = entry.getValue();
                if (from == null || from.equals(to)) {
                    continue;
                }
                for (Map.Entry<Integer, Position> other : current.entrySet()) {
                    if (other.getKey().equals(entry.getKey())) {
                        continue;
                    }
                    boolean swapped = other.getValue().equals(from)
                            && to.equals(previous.get(other.getKey()));
                    assertTrue(!swapped, "tick " + engine.tick() + " 에 자리 맞바꿈이 발생했다");
                }
            }
            previous = current;
        }
    }

    @Test
    @DisplayName("로봇은 선반 위에 올라가지 않는다")
    void robotsStayOnWalkableCells() {
        SimulationEngine engine = new SimulationEngine(
                config(16), new SpaceTimeAStar(), new GreedyAllocator());
        engine.run(500);

        for (Robot robot : engine.robots()) {
            assertTrue(engine.warehouse().isWalkable(robot.position()));
        }
    }

    @Test
    @DisplayName("주문이 실제로 완료되며 완료 시각이 생성 시각보다 뒤다")
    void ordersComplete() {
        SimulationEngine engine = new SimulationEngine(
                config(12), new SpaceTimeAStar(), new GreedyAllocator());
        engine.run(1000);

        assertTrue(engine.completedOrders().size() > 50,
                "완료 " + engine.completedOrders().size() + "건");
        for (Order order : engine.completedOrders()) {
            assertTrue(order.turnaroundTicks() > 0);
        }
    }

    @Test
    @DisplayName("시공간 예약 방식이 단순 A*보다 처리량이 높다")
    void spaceTimePlannerOutperformsBaseline() {
        SimulationEngine baseline = new SimulationEngine(
                config(16), new SimpleAStar(), new GreedyAllocator());
        baseline.run(1200);

        SimulationEngine improved = new SimulationEngine(
                config(16), new SpaceTimeAStar(), new GreedyAllocator());
        improved.run(1200);

        assertTrue(improved.metrics().throughputPer100Ticks()
                        > baseline.metrics().throughputPer100Ticks(),
                "시공간=" + improved.metrics().throughputPer100Ticks()
                        + " 단순=" + baseline.metrics().throughputPer100Ticks());
    }

    @Test
    @DisplayName("로봇 수를 실행 중 변경할 수 있다")
    void robotCountIsAdjustable() {
        SimulationEngine engine = new SimulationEngine(
                config(10), new SpaceTimeAStar(), new GreedyAllocator());
        engine.run(100);

        engine.setRobotCount(25);
        assertEquals(25, engine.robots().size());

        engine.setRobotCount(5);
        assertEquals(5, engine.robots().size());

        engine.run(100);
        Set<Position> occupied = new HashSet<>();
        for (Robot robot : engine.robots()) {
            assertTrue(occupied.add(robot.position()));
        }
    }

    private Map<Integer, Position> positions(SimulationEngine engine) {
        Map<Integer, Position> map = new HashMap<>();
        for (Robot robot : engine.robots()) {
            map.put(robot.id(), robot.position());
        }
        return map;
    }
}
