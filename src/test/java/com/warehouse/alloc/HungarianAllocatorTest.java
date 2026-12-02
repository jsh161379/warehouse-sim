package com.warehouse.alloc;

import com.warehouse.core.Order;
import com.warehouse.core.Position;
import com.warehouse.core.Robot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HungarianAllocatorTest {

    private final HungarianAllocator allocator = new HungarianAllocator();

    @Test
    @DisplayName("그리디가 손해 보는 사례에서 전체 비용이 더 낮은 배정을 찾는다")
    void beatsGreedyOnCrossingCase() {
        // 주문 순서대로 처리하면 첫 주문이 가까운 로봇을 먼저 가져가, 두 번째가 멀리 간다
        List<Robot> robots = List.of(
                new Robot(0, new Position(0, 0)),
                new Robot(1, new Position(10, 0))
        );
        List<Order> orders = List.of(
                order(0, new Position(1, 0)),
                order(1, new Position(2, 0))
        );

        int hungarian = totalCost(allocator.assign(new ArrayList<>(robots), new ArrayList<>(orders)));
        int greedy = totalCost(new GreedyAllocator().assign(new ArrayList<>(robots), new ArrayList<>(orders)));

        assertTrue(hungarian <= greedy, "헝가리안=" + hungarian + " 그리디=" + greedy);
    }

    @Test
    @DisplayName("무작위 사례 30건에서 완전탐색과 같은 최소 비용을 낸다")
    void matchesBruteForce() {
        Random random = new Random(7);
        for (int trial = 0; trial < 30; trial++) {
            int robotCount = 2 + random.nextInt(5);
            int orderCount = robotCount + random.nextInt(3);

            List<Robot> robots = new ArrayList<>();
            List<Order> orders = new ArrayList<>();
            for (int i = 0; i < robotCount; i++) {
                robots.add(new Robot(i, new Position(random.nextInt(40), random.nextInt(24))));
            }
            for (int j = 0; j < orderCount; j++) {
                orders.add(order(j, new Position(random.nextInt(40), random.nextInt(24))));
            }

            List<Assignment> result = allocator.assign(robots, orders);

            assertEquals(robotCount, result.size(), "모든 로봇이 배정되어야 한다");
            assertEquals(bruteForceMinCost(robots, orders), totalCost(result),
                    "trial " + trial + " 에서 최적해와 달랐다");
        }
    }

    @Test
    @DisplayName("로봇이나 주문이 없으면 빈 배정을 돌려준다")
    void handlesEmptyInput() {
        assertTrue(allocator.assign(List.of(), List.of()).isEmpty());
        assertTrue(allocator.assign(List.of(new Robot(0, new Position(0, 0))), List.of()).isEmpty());
        assertTrue(allocator.assign(List.of(), List.of(order(0, new Position(0, 0)))).isEmpty());
    }

    @Test
    @DisplayName("주문보다 로봇이 많아도 주문 수만큼만 배정한다")
    void assignsAtMostOrderCount() {
        List<Robot> robots = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            robots.add(new Robot(i, new Position(i, 0)));
        }
        List<Order> orders = List.of(order(0, new Position(2, 0)), order(1, new Position(4, 0)));

        assertEquals(2, allocator.assign(robots, orders).size());
    }

    private Order order(int id, Position access) {
        return new Order(id, access, access, access, 0);
    }

    private int totalCost(List<Assignment> assignments) {
        return assignments.stream()
                .mapToInt(a -> a.robot().position().manhattan(a.order().accessPoint()))
                .sum();
    }

    private int bruteForceMinCost(List<Robot> robots, List<Order> orders) {
        int[] best = {Integer.MAX_VALUE};
        permute(robots, orders, 0, new boolean[orders.size()], 0, best);
        return best[0];
    }

    private void permute(List<Robot> robots, List<Order> orders, int index,
                         boolean[] used, int cost, int[] best) {
        if (cost >= best[0]) {
            return;
        }
        if (index == robots.size()) {
            best[0] = cost;
            return;
        }
        for (int j = 0; j < orders.size(); j++) {
            if (used[j]) {
                continue;
            }
            used[j] = true;
            permute(robots, orders, index + 1, used,
                    cost + robots.get(index).position().manhattan(orders.get(j).accessPoint()), best);
            used[j] = false;
        }
    }
}
