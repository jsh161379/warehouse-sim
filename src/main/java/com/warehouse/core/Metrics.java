package com.warehouse.core;

import java.util.List;

/**
 * 시뮬레이션 지표 수집기.
 *
 * <p>워밍업 구간 이후의 값만 집계해 초기 과도 상태가 결과를 흐리지 않게 한다.
 */
public final class Metrics {

    private final int[][] visitCount;
    private final int warmupTicks;

    private int ticksMeasured = 0;
    private int ordersCreated = 0;
    private int ordersCompleted = 0;
    private long turnaroundSum = 0;
    private long queueingSum = 0;
    private int deadlockEvents = 0;
    private int planFailures = 0;
    private long blockedTicks = 0;
    private long movedTicks = 0;
    private long busyTicks = 0;
    private long robotTicks = 0;

    public Metrics(int width, int height, int warmupTicks) {
        this.visitCount = new int[height][width];
        this.warmupTicks = warmupTicks;
    }

    public void onTick(int tick, List<Robot> robots) {
        for (Robot robot : robots) {
            Position p = robot.position();
            visitCount[p.y()][p.x()]++;
        }
        if (tick < warmupTicks) {
            return;
        }
        ticksMeasured++;
        robotTicks += robots.size();
        for (Robot robot : robots) {
            if (!robot.isIdle()) {
                busyTicks++;
            }
        }
    }

    public void onOrderCreated(int tick) {
        if (tick >= warmupTicks) {
            ordersCreated++;
        }
    }

    public void onOrderCompleted(Order order, int tick) {
        if (tick < warmupTicks) {
            return;
        }
        ordersCompleted++;
        turnaroundSum += order.turnaroundTicks();
        queueingSum += Math.max(0, order.queueingTicks());
    }

    public void onDeadlock(int tick) {
        if (tick >= warmupTicks) {
            deadlockEvents++;
        }
    }

    public void onPlanFailure(int tick) {
        if (tick >= warmupTicks) {
            planFailures++;
        }
    }

    public void onBlockedTick(int tick) {
        if (tick >= warmupTicks) {
            blockedTicks++;
        }
    }

    public void onMoveTick(int tick) {
        if (tick >= warmupTicks) {
            movedTicks++;
        }
    }

    public int ticksMeasured() {
        return ticksMeasured;
    }

    public int ordersCreated() {
        return ordersCreated;
    }

    public int ordersCompleted() {
        return ordersCompleted;
    }

    public int deadlockEvents() {
        return deadlockEvents;
    }

    public int planFailures() {
        return planFailures;
    }

    public long blockedTicks() {
        return blockedTicks;
    }

    public long movedTicks() {
        return movedTicks;
    }

    public int[][] visitCount() {
        return visitCount;
    }

    /** 100틱당 완료 주문 수. 서로 다른 길이의 실행을 비교하기 위한 정규화 값이다. */
    public double throughputPer100Ticks() {
        return ticksMeasured == 0 ? 0 : ordersCompleted * 100.0 / ticksMeasured;
    }

    /** 주문 생성부터 하역 완료까지 평균 틱. */
    public double averageTurnaround() {
        return ordersCompleted == 0 ? 0 : (double) turnaroundSum / ordersCompleted;
    }

    /** 주문 생성부터 로봇 배정까지 평균 대기 틱. */
    public double averageQueueing() {
        return ordersCompleted == 0 ? 0 : (double) queueingSum / ordersCompleted;
    }

    /** 로봇이 주문을 수행 중이던 시간 비율. */
    public double utilization() {
        return robotTicks == 0 ? 0 : (double) busyTicks / robotTicks;
    }

    /** 이동 시도 중 앞이 막혀 멈춘 비율. 혼잡도의 직접적인 지표다. */
    public double blockedRatio() {
        long attempts = movedTicks + blockedTicks;
        return attempts == 0 ? 0 : (double) blockedTicks / attempts;
    }
}
