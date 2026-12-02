package com.warehouse.core;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * 창고 로봇 한 대.
 *
 * <p>상태 머신({@link RobotState})과 현재 따라가는 경로를 들고 있다.
 * 경로는 계획 시점에 통째로 받아 두고 한 틱에 한 칸씩 소비한다.
 */
public final class Robot {

    private final int id;
    private Position position;
    private RobotState state = RobotState.IDLE;
    private Order currentOrder;

    /** 현재 따라가는 경로. 자기 현재 위치는 제외하고, 앞으로 밟을 칸만 담는다. */
    private final Deque<Position> path = new ArrayDeque<>();

    /** 집기/하역에 남은 틱 수. */
    private int actionTicksLeft = 0;

    /** 경로 계획에 연속으로 실패한 횟수. 교착 판정에 쓴다. */
    private int planFailures = 0;

    /** 앞이 막혀 연속으로 움직이지 못한 틱 수. 교착 판정에 쓴다. */
    private int blockedStreak = 0;

    /** 통계용 누적치. */
    private int busyTicks = 0;
    private int waitTicks = 0;
    private int movedTicks = 0;

    public Robot(int id, Position start) {
        this.id = id;
        this.position = start;
    }

    public int id() {
        return id;
    }

    public Position position() {
        return position;
    }

    public void setPosition(Position position) {
        this.position = position;
    }

    public RobotState state() {
        return state;
    }

    public void setState(RobotState state) {
        this.state = state;
    }

    public Order currentOrder() {
        return currentOrder;
    }

    public void setCurrentOrder(Order order) {
        this.currentOrder = order;
    }

    public boolean isIdle() {
        return state == RobotState.IDLE;
    }

    /** 이동 중이며 따라갈 경로가 남아 있는지. */
    public boolean hasPath() {
        return !path.isEmpty();
    }

    public Position peekNextStep() {
        return path.peek();
    }

    public Position pollNextStep() {
        return path.poll();
    }

    public void setPath(List<Position> newPath) {
        path.clear();
        path.addAll(newPath);
    }

    public void clearPath() {
        path.clear();
    }

    /** UI에서 경로를 그릴 때 쓰는 읽기 전용 스냅샷. */
    public List<Position> pathSnapshot() {
        return Collections.unmodifiableList(List.copyOf(path));
    }

    public int actionTicksLeft() {
        return actionTicksLeft;
    }

    public void startAction(int ticks) {
        this.actionTicksLeft = ticks;
    }

    /** 집기/하역 진행. 남은 틱이 0이 되면 true 를 돌려준다. */
    public boolean tickAction() {
        if (actionTicksLeft > 0) {
            actionTicksLeft--;
        }
        return actionTicksLeft == 0;
    }

    public int planFailures() {
        return planFailures;
    }

    public void recordPlanFailure() {
        planFailures++;
    }

    public void resetPlanFailures() {
        planFailures = 0;
    }

    public int blockedStreak() {
        return blockedStreak;
    }

    public void recordBlockedTick() {
        blockedStreak++;
    }

    public void resetBlockedStreak() {
        blockedStreak = 0;
    }

    public int busyTicks() {
        return busyTicks;
    }

    public int waitTicks() {
        return waitTicks;
    }

    public int movedTicks() {
        return movedTicks;
    }

    public void recordBusyTick() {
        busyTicks++;
    }

    public void recordWaitTick() {
        waitTicks++;
    }

    public void recordMoveTick() {
        movedTicks++;
    }

    /** 현재 목표 지점. 대기 중이면 null. */
    public Position target() {
        if (currentOrder == null) {
            return null;
        }
        return switch (state) {
            case TO_SHELF, PICKING -> currentOrder.accessPoint();
            case TO_STATION, DROPPING -> currentOrder.station();
            default -> null;
        };
    }
}
