package com.warehouse.alloc;

import com.warehouse.core.Order;
import com.warehouse.core.Robot;

import java.util.List;

/**
 * 대기 중인 주문을 유휴 로봇에 배정하는 전략.
 *
 * <p>{@link GreedyAllocator} 와 {@link HungarianAllocator} 를 갈아끼우며
 * 전체 완료 시간이 어떻게 달라지는지 비교하기 위해 인터페이스로 분리했다.
 */
public interface TaskAllocator {

    /**
     * 배정을 계산한다. 반환된 쌍만 실제로 배정되며, 남은 주문은 다음 틱으로 넘어간다.
     *
     * @param idleRobots    유휴 로봇 목록
     * @param pendingOrders 미배정 주문 목록(생성 순서)
     */
    List<Assignment> assign(List<Robot> idleRobots, List<Order> pendingOrders);

    String name();
}
