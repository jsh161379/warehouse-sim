package com.warehouse.alloc;

import com.warehouse.core.Order;
import com.warehouse.core.Robot;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 그리디 배정.
 *
 * <p>주문을 생성 순서대로 보면서 그때그때 가장 가까운 유휴 로봇을 붙인다.
 * 구현이 단순하고 O(주문수 x 로봇수) 로 빠르지만, 앞선 주문이 로봇을 먼저 가져가므로
 * 전체 이동거리 합이 최소가 된다는 보장은 없다. 그 손해가 실제로 얼마인지를
 * {@link HungarianAllocator} 와 비교해 수치로 확인하는 것이 이 구현의 목적이다.
 */
public final class GreedyAllocator implements TaskAllocator {

    @Override
    public List<Assignment> assign(List<Robot> idleRobots, List<Order> pendingOrders) {
        List<Assignment> result = new ArrayList<>();
        Set<Integer> taken = new HashSet<>();

        for (Order order : pendingOrders) {
            Robot best = null;
            int bestDistance = Integer.MAX_VALUE;
            for (Robot robot : idleRobots) {
                if (taken.contains(robot.id())) {
                    continue;
                }
                int distance = robot.position().manhattan(order.accessPoint());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = robot;
                }
            }
            if (best == null) {
                break; // 남은 유휴 로봇이 없다
            }
            taken.add(best.id());
            result.add(new Assignment(best, order));
        }
        return result;
    }

    @Override
    public String name() {
        return "그리디 배정";
    }
}
