package com.warehouse.core;

/**
 * 시뮬레이션 실행 설정.
 *
 * <p>비교 실험에서 이 설정만 바꿔가며 같은 엔진을 돌린다.
 */
public final class SimulationConfig {

    public int width = 40;
    public int height = 24;
    public int shelfBlockWidth = 2;
    public int shelfBlockHeight = 4;
    public int stationCount = 4;

    public int robotCount = 10;

    /** 틱당 평균 주문 발생 수. 포화 모드에서는 무시된다. */
    public double orderArrivalRate = 0.25;

    /**
     * 0보다 크면 포화 모드. 미배정 주문 수를 항상 이 값으로 유지한다.
     * 로봇이 일감을 기다리는 일이 없으므로 최대 처리량 측정에 쓴다.
     */
    public int saturatedBacklog = 0;

    /** 선반에서 물건을 집는 데 걸리는 틱. */
    public int pickTicks = 3;

    /** 스테이션에서 하역하는 데 걸리는 틱. */
    public int dropTicks = 2;

    /** 앞이 막힌 채 이 틱 수를 넘기면 교착으로 보고 해소 동작을 수행한다. */
    public int deadlockThreshold = 8;

    /** 유휴 로봇이 자기 칸을 선점해 두는 틱 수. */
    public int stationaryHorizon = 12;

    public long seed = 42L;

    public int maxTicks = 3000;

    /** 통계 집계를 시작하는 틱. 초기 과도 구간을 제외하기 위한 워밍업. */
    public int warmupTicks = 300;

    public SimulationConfig copy() {
        SimulationConfig c = new SimulationConfig();
        c.width = width;
        c.height = height;
        c.shelfBlockWidth = shelfBlockWidth;
        c.shelfBlockHeight = shelfBlockHeight;
        c.stationCount = stationCount;
        c.robotCount = robotCount;
        c.orderArrivalRate = orderArrivalRate;
        c.saturatedBacklog = saturatedBacklog;
        c.pickTicks = pickTicks;
        c.dropTicks = dropTicks;
        c.deadlockThreshold = deadlockThreshold;
        c.stationaryHorizon = stationaryHorizon;
        c.seed = seed;
        c.maxTicks = maxTicks;
        c.warmupTicks = warmupTicks;
        return c;
    }
}
