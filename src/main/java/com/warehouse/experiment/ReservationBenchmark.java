package com.warehouse.experiment;

import com.warehouse.core.Position;
import com.warehouse.planning.ReservationTable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 예약 테이블 삭제 성능 비교 벤치마크.
 *
 * <p>개발 중 로봇 수를 늘리자 시뮬레이션이 급격히 느려졌고, 원인은 경로 재계획 때마다
 * 호출되는 "그 로봇의 기존 예약 전부 삭제"였다. 처음 구현은 테이블 전체를 순회하며
 * 소유자가 일치하는 항목을 지웠기 때문에, 삭제 한 번의 비용이 테이블 전체 크기에 비례했다.
 * 로봇마다 자기 예약 목록을 들고 있는 역인덱스를 추가해 이를 해당 로봇의 예약 수에만
 * 비례하도록 바꿨다. 이 클래스는 그 개선 폭을 직접 측정한다.
 *
 * <p>실행: {@code java -cp build com.warehouse.experiment.ReservationBenchmark}
 */
public final class ReservationBenchmark {

    private static final int RESERVATIONS_PER_ROBOT = 40;

    public static void main(String[] args) {
        System.out.println("=== 예약 테이블 clearRobot() 성능 비교 ===");
        System.out.printf("  (로봇 1대당 예약 %d칸, 전체 로봇의 예약을 한 번씩 삭제)%n%n",
                RESERVATIONS_PER_ROBOT);
        System.out.printf("  %-10s %-18s %-18s %-10s%n", "로봇수", "전체순회(ms)", "역인덱스(ms)", "배수");
        System.out.println("  " + "-".repeat(58));

        for (int robots : new int[]{10, 20, 40, 80, 160, 320, 640}) {
            warmup(robots);
            double naive = measureNaive(robots);
            double indexed = measureIndexed(robots);
            System.out.printf("  %-10d %-18.2f %-18.2f %-10s%n",
                    robots, naive, indexed,
                    indexed > 0 ? String.format("%.1f배", naive / indexed) : "-");
        }
    }

    /** JIT 컴파일이 끝난 뒤 측정하도록 같은 작업을 몇 차례 버린다. */
    private static void warmup(int robots) {
        for (int i = 0; i < 5; i++) {
            measureNaive(robots);
            measureIndexed(robots);
        }
    }

    /** 현재 구현: 로봇별 역인덱스를 사용한다. */
    private static double measureIndexed(int robots) {
        ReservationTable table = new ReservationTable();
        for (int id = 0; id < robots; id++) {
            for (int k = 0; k < RESERVATIONS_PER_ROBOT; k++) {
                table.reserve(new Position(id, k), k, id);
            }
        }
        long start = System.nanoTime();
        for (int id = 0; id < robots; id++) {
            table.clearRobot(id);
        }
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    /** 초기 구현: 삭제할 때마다 테이블 전체를 순회한다. */
    private static double measureNaive(int robots) {
        NaiveTable table = new NaiveTable();
        for (int id = 0; id < robots; id++) {
            for (int k = 0; k < RESERVATIONS_PER_ROBOT; k++) {
                table.reserve(new Position(id, k), k, id);
            }
        }
        long start = System.nanoTime();
        for (int id = 0; id < robots; id++) {
            table.clearRobot(id);
        }
        return (System.nanoTime() - start) / 1_000_000.0;
    }

    /** 비교용으로 남겨 둔 초기 구현. 역인덱스 없이 전체를 훑어 삭제한다. */
    private static final class NaiveTable {
        private final Map<Integer, Map<Position, Integer>> byTime = new HashMap<>();

        void reserve(Position p, int time, int robotId) {
            byTime.computeIfAbsent(time, k -> new HashMap<>()).put(p, robotId);
        }

        void clearRobot(int robotId) {
            Iterator<Map.Entry<Integer, Map<Position, Integer>>> it = byTime.entrySet().iterator();
            while (it.hasNext()) {
                Map<Position, Integer> slice = it.next().getValue();
                slice.values().removeIf(owner -> owner == robotId);
                if (slice.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    private ReservationBenchmark() {
    }
}
