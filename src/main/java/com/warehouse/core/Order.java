package com.warehouse.core;

/**
 * 하나의 피킹 주문.
 *
 * <p>목표 선반과 그 선반에 접근할 통로 칸, 그리고 하역할 스테이션을 가진다.
 * 생성 시각과 완료 시각을 기록해 평균 완료 시간을 계산한다.
 */
public final class Order {

    private final int id;
    private final Position shelf;
    private final Position accessPoint;
    private final Position station;
    private final int createdTick;

    private int assignedTick = -1;
    private int completedTick = -1;
    private int assignedRobotId = -1;

    public Order(int id, Position shelf, Position accessPoint, Position station, int createdTick) {
        this.id = id;
        this.shelf = shelf;
        this.accessPoint = accessPoint;
        this.station = station;
        this.createdTick = createdTick;
    }

    public int id() {
        return id;
    }

    public Position shelf() {
        return shelf;
    }

    public Position accessPoint() {
        return accessPoint;
    }

    public Position station() {
        return station;
    }

    public int createdTick() {
        return createdTick;
    }

    public int assignedTick() {
        return assignedTick;
    }

    public int completedTick() {
        return completedTick;
    }

    public int assignedRobotId() {
        return assignedRobotId;
    }

    public void markAssigned(int tick, int robotId) {
        this.assignedTick = tick;
        this.assignedRobotId = robotId;
    }

    public void markCompleted(int tick) {
        this.completedTick = tick;
    }

    public boolean isCompleted() {
        return completedTick >= 0;
    }

    /** 생성부터 하역 완료까지 걸린 틱 수. 미완료면 -1. */
    public int turnaroundTicks() {
        return isCompleted() ? completedTick - createdTick : -1;
    }

    /** 생성부터 로봇 배정까지 기다린 틱 수. 미배정이면 -1. */
    public int queueingTicks() {
        return assignedTick >= 0 ? assignedTick - createdTick : -1;
    }
}
