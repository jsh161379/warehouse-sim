package com.warehouse.core;

/** 창고 격자 한 칸의 종류. */
public enum CellType {
    /** 로봇이 통행 가능한 통로. */
    AISLE,
    /** 선반. 통행 불가이며, 인접한 통로 칸에서 물건을 집는다. */
    SHELF,
    /** 피킹 스테이션. 통행 가능하며 운반 완료 지점이다. */
    STATION
}
