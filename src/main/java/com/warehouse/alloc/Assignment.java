package com.warehouse.alloc;

import com.warehouse.core.Order;
import com.warehouse.core.Robot;

/** 로봇 한 대에 주문 하나를 배정한 결과. */
public record Assignment(Robot robot, Order order) {
}
