package com.warehouse.experiment;

import com.warehouse.alloc.GreedyAllocator;
import com.warehouse.alloc.HungarianAllocator;
import com.warehouse.alloc.TaskAllocator;
import com.warehouse.core.Metrics;
import com.warehouse.core.SimulationConfig;
import com.warehouse.core.SimulationEngine;
import com.warehouse.planning.PathPlanner;
import com.warehouse.planning.SimpleAStar;
import com.warehouse.planning.SpaceTimeAStar;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 헤드리스 비교 실험 실행기.
 *
 * <p>UI 없이 엔진만 돌려 포트폴리오에 넣을 수치를 만든다. 결과는 콘솔 표와
 * CSV 파일로 동시에 출력하므로 스프레드시트에서 바로 그래프를 그릴 수 있다.
 *
 * <p>실행: {@code java -cp build com.warehouse.experiment.ExperimentRunner [출력폴더]}
 */
public final class ExperimentRunner {

    private final Path outputDir;

    public ExperimentRunner(Path outputDir) {
        this.outputDir = outputDir;
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "results");
        Files.createDirectories(out);
        ExperimentRunner runner = new ExperimentRunner(out);
        runner.experiment1CollisionAvoidance();
        runner.experiment2RobotCountScaling();
        runner.experiment3Allocation();
        System.out.println("\nCSV 저장 위치: " + out.toAbsolutePath());
    }

    // ------------------------------------------------------- 실험 1

    /** 충돌 회피 방식 비교. 같은 조건에서 단순 A*와 시공간 예약 A*를 돌린다. */
    public void experiment1CollisionAvoidance() throws IOException {
        System.out.println("\n=== 실험 1. 충돌 회피 방식 비교 (로봇 16대, 포화 주문) ===");
        header("방식", "처리량/100틱", "평균완료(틱)", "막힘비율", "교착해소", "계획실패", "가동률");

        List<String[]> rows = new ArrayList<>();
        for (PathPlanner planner : List.of(new SimpleAStar(), new SpaceTimeAStar())) {
            SimulationConfig config = baseConfig();
            config.robotCount = 16;
            config.saturatedBacklog = 40;

            SimulationEngine engine = new SimulationEngine(config, planner, new GreedyAllocator());
            engine.runToCompletion();
            Metrics m = engine.metrics();

            String[] row = {
                    planner.name(),
                    fmt(m.throughputPer100Ticks()),
                    fmt(m.averageTurnaround()),
                    pct(m.blockedRatio()),
                    String.valueOf(m.deadlockEvents()),
                    String.valueOf(m.planFailures()),
                    pct(m.utilization())
            };
            rows.add(row);
            printRow(row);
        }
        writeCsv("experiment1_collision_avoidance.csv",
                new String[]{"method", "throughput_per_100_ticks", "avg_turnaround_ticks",
                        "blocked_ratio", "deadlock_events", "plan_failures", "utilization"},
                rows);
    }

    // ------------------------------------------------------- 실험 2

    /**
     * 로봇 대수별 처리량 곡선.
     *
     * <p>이 프로젝트에서 가장 중요한 실험이다. 로봇을 늘리면 처리량이 계속 오를 것 같지만,
     * 어느 지점부터는 통로 혼잡이 이득을 잡아먹기 시작한다. 그 변곡점을 찾는 것이 목적이다.
     */
    public void experiment2RobotCountScaling() throws IOException {
        System.out.println("\n=== 실험 2. 로봇 대수별 처리량 (시공간 예약 A*, 포화 주문) ===");
        header("로봇수", "처리량/100틱", "대당 처리량", "평균완료(틱)", "막힘비율", "교착해소");

        List<String[]> rows = new ArrayList<>();
        int[] counts = {1, 2, 4, 6, 8, 10, 12, 16, 20, 24, 28, 32, 36, 40};
        for (int count : counts) {
            SimulationConfig config = baseConfig();
            config.robotCount = count;
            config.saturatedBacklog = Math.max(40, count * 3);

            SimulationEngine engine = new SimulationEngine(config, new SpaceTimeAStar(), new GreedyAllocator());
            engine.runToCompletion();
            Metrics m = engine.metrics();

            double throughput = m.throughputPer100Ticks();
            String[] row = {
                    String.valueOf(count),
                    fmt(throughput),
                    fmt(throughput / count),
                    fmt(m.averageTurnaround()),
                    pct(m.blockedRatio()),
                    String.valueOf(m.deadlockEvents())
            };
            rows.add(row);
            printRow(row);
        }
        writeCsv("experiment2_robot_scaling.csv",
                new String[]{"robots", "throughput_per_100_ticks", "throughput_per_robot",
                        "avg_turnaround_ticks", "blocked_ratio", "deadlock_events"},
                rows);

        // 변곡점을 찾아 요약한다
        double best = -1;
        String bestCount = "?";
        for (String[] row : rows) {
            double value = Double.parseDouble(row[1]);
            if (value > best) {
                best = value;
                bestCount = row[0];
            }
        }
        System.out.printf("  -> 처리량 최대 지점: 로봇 %s대 (%.2f건/100틱)%n", bestCount, best);
    }

    // ------------------------------------------------------- 실험 3

    /** 작업 할당 방식 비교. 그리디와 헝가리안을 여러 로봇 수에서 돌린다. */
    public void experiment3Allocation() throws IOException {
        System.out.println("\n=== 실험 3. 작업 할당 방식 비교 (시공간 예약 A*) ===");
        header("로봇수", "할당방식", "처리량/100틱", "평균완료(틱)", "평균배정대기(틱)");

        List<String[]> rows = new ArrayList<>();
        for (int count : new int[]{8, 16, 24}) {
            for (TaskAllocator allocator : List.of(new GreedyAllocator(), new HungarianAllocator())) {
                SimulationConfig config = baseConfig();
                config.robotCount = count;
                config.saturatedBacklog = Math.max(40, count * 3);

                SimulationEngine engine = new SimulationEngine(config, new SpaceTimeAStar(), allocator);
                engine.runToCompletion();
                Metrics m = engine.metrics();

                String[] row = {
                        String.valueOf(count),
                        allocator.name(),
                        fmt(m.throughputPer100Ticks()),
                        fmt(m.averageTurnaround()),
                        fmt(m.averageQueueing())
                };
                rows.add(row);
                printRow(row);
            }
        }
        writeCsv("experiment3_allocation.csv",
                new String[]{"robots", "allocator", "throughput_per_100_ticks",
                        "avg_turnaround_ticks", "avg_queueing_ticks"},
                rows);
    }

    // ------------------------------------------------------- 유틸

    private SimulationConfig baseConfig() {
        SimulationConfig config = new SimulationConfig();
        config.width = 40;
        config.height = 24;
        config.shelfBlockWidth = 2;
        config.shelfBlockHeight = 4;
        config.stationCount = 4;
        config.maxTicks = 2000;
        config.warmupTicks = 200;
        config.seed = 42L;
        return config;
    }

    private void header(String... cols) {
        StringBuilder sb = new StringBuilder("  ");
        for (String col : cols) {
            sb.append(String.format("%-16s", col));
        }
        System.out.println(sb);
        System.out.println("  " + "-".repeat(16 * cols.length));
    }

    private void printRow(String[] cols) {
        StringBuilder sb = new StringBuilder("  ");
        for (String col : cols) {
            sb.append(String.format("%-16s", col));
        }
        System.out.println(sb);
    }

    private void writeCsv(String filename, String[] header, List<String[]> rows) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(outputDir.resolve(filename)))) {
            writer.println(String.join(",", header));
            for (String[] row : rows) {
                writer.println(String.join(",", row));
            }
        }
    }

    private static String fmt(double value) {
        return String.format("%.2f", value);
    }

    private static String pct(double ratio) {
        return String.format("%.1f%%", ratio * 100);
    }
}
