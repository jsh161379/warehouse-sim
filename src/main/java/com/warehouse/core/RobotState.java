package com.warehouse.core;

/** 로봇 상태 머신의 상태 집합. */
public enum RobotState {
    /** 대기 중. 할당 가능. */
    IDLE,
    /** 선반 앞 통로 칸으로 이동 중. */
    TO_SHELF,
    /** 선반에서 물건을 집는 중(고정 틱 소요). */
    PICKING,
    /** 물건을 싣고 피킹 스테이션으로 이동 중. */
    TO_STATION,
    /** 스테이션에서 하역 중(고정 틱 소요). */
    DROPPING
}
