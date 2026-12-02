package com.warehouse.core;

import com.warehouse.alloc.Assignment;
import com.warehouse.alloc.TaskAllocator;
import com.warehouse.planning.PathPlanner;
import com.warehouse.planning.ReservationTable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Random;

/**
 * 시뮬레이션 본체. 한 틱에 벌어지는 일을 순서대로 처리한다.
 *
 * <pre>
 *   1. 주문 생성
 *   2. 유휴 로봇에 주문 배정
 *   3. 경로가 필요한 로봇의 경로 계획 (먼저 계획한 로봇이 뒤 로봇의 제약이 된다)
 *   4. 로봇 이동 - 연쇄 이동과 정면 충돌을 함께 처리
 *   5. 집기/하역 진행, 상태 전이
 *   6. 교착 감지와 해소
 *   7. 지표 집계
 * </pre>
 *
 * <p>JavaFX 에 의존하지 않으므로 헤드리스로 실행해 실험 수치를 뽑을 수 있고,
 * UI 는 이 엔진의 상태를 읽어 그리기만 한다.
 */
public final class SimulationEngine {

    private static final int[][] DIRECTIONS = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    private final SimulationConfig config;
    private final Warehouse warehouse;
    private final List<Robot> robots = new ArrayList<>();
    private final Queue<Order> pendingOrders = new LinkedList<>();
    private final List<Order> completedOrders = new ArrayList<>();
    private final ReservationTable reservations = new ReservationTable();
    private final Metrics metrics;
    private final Random random;

    private PathPlanner planner;
    private TaskAllocator allocator;

    /** 유휴 로봇의 자리 선점 상태: 로봇 id -> 선점한 칸. 불필요한 재예약을 피하기 위한 캐시. */
    private final Map<Integer, Position> stationaryAt = new HashMap<>();

    /** 유휴 로봇의 자리 선점 만료 시각: 로봇 id -> 이 시각까지 예약되어 있다. */
    private final Map<Integer, Integer> stationaryUntil = new HashMap<>();

    private int tick = 0;
    private int nextOrderId = 1;
    private double arrivalAccumulator = 0;

    public SimulationEngine(SimulationConfig config, PathPlanner planner, TaskAllocator allocator) {
        this.config = config;
        this.planner = planner;
        this.allocator = allocator;
        this.random = new Random(config.seed);
        this.warehouse = Warehouse.createDefault(config.width, config.height,
                config.shelfBlockWidth, config.shelfBlockHeight, config.stationCount);
        this.metrics = new Metrics(config.width, config.height, config.warmupTicks);
        spawnRobots(config.robotCount);
    }

    private void spawnRobots(int count) {
        List<Position> cells = new ArrayList<>(warehouse.walkableCells());
        Collections.shuffle(cells, random);
        for (int i = 0; i < count && i < cells.size(); i++) {
            robots.add(new Robot(i, cells.get(i)));
        }
    }

    // ------------------------------------------------------------------ 틱

    public void step() {
        tick++;
        reservations.pruneBefore(tick);

        generateOrders();
        reserveStationaryRobots();
        allocateOrders();
        planPaths();
        moveRobots();
        progressActions();

        metrics.onTick(tick, robots);
    }

    /** 1. 주문 생성. 포화 모드에서는 대기열 길이를 일정하게 유지한다. */
    private void generateOrders() {
        if (config.saturatedBacklog > 0) {
            while (pendingOrders.size() < config.saturatedBacklog) {
                pendingOrders.add(createOrder());
            }
            return;
        }
        arrivalAccumulator += config.orderArrivalRate;
        while (arrivalAccumulator >= 1.0) {
            arrivalAccumulator -= 1.0;
            pendingOrders.add(createOrder());
        }
    }

    private Order createOrder() {
        List<Position> shelves = warehouse.shelves();
        Position shelf;
        List<Position> access;
        do {
            shelf = shelves.get(random.nextInt(shelves.size()));
            access = warehouse.accessPointsOf(shelf);
        } while (access.isEmpty());

        Position accessPoint = access.get(random.nextInt(access.size()));
        Position station = warehouse.stations().get(random.nextInt(warehouse.stations().size()));
        Order order = new Order(nextOrderId++, shelf, accessPoint, station, tick);
        metrics.onOrderCreated(tick);
        return order;
    }

    /**
     * 2-1. 제자리에 머무는 로봇의 칸을 선점해 둔다.
     *
     * <p>유휴 로봇과 집기/하역 중인 로봇은 당분간 움직이지 않으므로, 다른 로봇이
     * 그 칸을 지나가도록 계획하면 실행 단계에서 막힌다. 미리 예약해 두면
     * 계획 단계에서 우회하거나 대기하는 경로가 나온다. 영구히 예약하면 통로가
     * 막혀 버리므로 {@code stationaryHorizon} 만큼만 선점한다.
     */
    private void reserveStationaryRobots() {
        if (!planner.usesReservations()) {
            return;
        }
        for (Robot robot : robots) {
            boolean stationary = robot.isIdle()
                    || robot.state() == RobotState.PICKING
                    || robot.state() == RobotState.DROPPING;
            if (!stationary) {
                stationaryAt.remove(robot.id());
                stationaryUntil.remove(robot.id());
                continue;
            }

            // 같은 칸에 머물러 있고 선점 구간이 아직 넉넉하면 다시 예약하지 않는다.
            // 매 틱 전부 지우고 다시 넣으면 로봇 수에 비례해 비용이 커진다.
            Position held = stationaryAt.get(robot.id());
            Integer until = stationaryUntil.get(robot.id());
            boolean samePlace = robot.position().equals(held);
            boolean stillValid = until != null && until > tick + 2;
            if (samePlace && stillValid) {
                continue;
            }

            reservations.clearRobot(robot.id());
            int expiry = tick + config.stationaryHorizon;
            reservations.reserveRange(robot.position(), tick, expiry, robot.id());
            stationaryAt.put(robot.id(), robot.position());
            stationaryUntil.put(robot.id(), expiry);
        }
    }

    /** 2-2. 유휴 로봇에 미배정 주문을 배정한다. */
    private void allocateOrders() {
        if (pendingOrders.isEmpty()) {
            return;
        }
        List<Robot> idle = robots.stream().filter(Robot::isIdle).toList();
        if (idle.isEmpty()) {
            return;
        }

        // 배정 후보는 대기열 앞쪽 일부만 본다. 헝가리안이 O(n^3) 이므로 행렬 크기를 제한한다.
        int window = Math.min(pendingOrders.size(), Math.max(idle.size() * 2, 8));
        List<Order> candidates = new ArrayList<>(pendingOrders).subList(0, window);

        List<Assignment> assignments = allocator.assign(idle, candidates);
        for (Assignment assignment : assignments) {
            Robot robot = assignment.robot();
            Order order = assignment.order();
            pendingOrders.remove(order);
            order.markAssigned(tick, robot.id());
            robot.setCurrentOrder(order);
            robot.setState(RobotState.TO_SHELF);
            robot.clearPath();
            robot.resetBlockedStreak();
        }
    }

    /** 3. 경로가 필요한 로봇의 경로를 계획한다. */
    private void planPaths() {
        for (Robot robot : robots) {
            if (robot.state() != RobotState.TO_SHELF && robot.state() != RobotState.TO_STATION) {
                continue;
            }
            if (robot.hasPath()) {
                continue;
            }
            Position goal = robot.target();
            if (goal == null) {
                continue;
            }
            if (robot.position().equals(goal)) {
                arriveAtTarget(robot);
                continue;
            }

            if (planner.usesReservations()) {
                reservations.clearRobot(robot.id());
            }
            List<Position> path = planner.plan(warehouse, robot.id(),
                    robot.position(), goal, tick, reservations);

            if (path.isEmpty()) {
                robot.recordPlanFailure();
                metrics.onPlanFailure(tick);
                if (planner.usesReservations()) {
                    // 계획에 실패했어도 현재 칸은 지켜 둔다
                    reservations.reserveRange(robot.position(), tick,
                            tick + config.stationaryHorizon, robot.id());
                }
                continue;
            }

            robot.resetPlanFailures();
            robot.setPath(path);
            stationaryAt.remove(robot.id());
            stationaryUntil.remove(robot.id());
            if (planner.usesReservations()) {
                reservePath(robot, path);
            }
        }
    }

    /** 계획된 경로 전체를 시공간 예약 테이블에 등록한다. */
    private void reservePath(Robot robot, List<Position> path) {
        reservations.reserve(robot.position(), tick, robot.id());
        int t = tick;
        for (Position p : path) {
            t++;
            reservations.reserve(p, t, robot.id());
        }
        // 도착 후 집기/하역하는 동안에도 그 칸을 점유한다
        int hold = Math.max(config.pickTicks, config.dropTicks) + 1;
        reservations.reserveRange(path.get(path.size() - 1), t, t + hold, robot.id());
    }

    /**
     * 4. 로봇을 한 칸씩 이동시킨다.
     *
     * <p>모든 로봇이 동시에 움직이므로 단순히 순서대로 처리하면 틀린다.
     * 앞 로봇이 비켜 주면 뒤 로봇도 따라 들어갈 수 있는 연쇄 이동을 살리기 위해,
     * 더 이상 움직일 로봇이 없을 때까지 패스를 반복한다. 서로의 칸을 맞바꾸려는
     * 정면 충돌은 어느 쪽도 선행 조건을 만족하지 못해 자연히 차단된다.
     */
    private void moveRobots() {
        Map<Position, Robot> occupancy = new HashMap<>();
        for (Robot robot : robots) {
            occupancy.put(robot.position(), robot);
        }

        List<Robot> movers = new ArrayList<>();
        for (Robot robot : robots) {
            if (robot.hasPath() && robot.actionTicksLeft() == 0) {
                movers.add(robot);
            }
        }

        boolean progressed = true;
        while (progressed) {
            progressed = false;
            for (Robot robot : new ArrayList<>(movers)) {
                Position next = robot.peekNextStep();
                if (next == null) {
                    movers.remove(robot);
                    continue;
                }
                if (occupancy.containsKey(next)) {
                    continue; // 아직 비지 않았다. 다음 패스에서 다시 본다
                }
                occupancy.remove(robot.position());
                robot.pollNextStep();
                robot.setPosition(next);
                occupancy.put(next, robot);
                robot.recordMoveTick();
                robot.resetBlockedStreak();
                metrics.onMoveTick(tick);
                movers.remove(robot);
                progressed = true;
            }
        }

        // 끝까지 움직이지 못한 로봇은 막힌 것으로 기록한다
        for (Robot robot : movers) {
            robot.recordBlockedTick();
            robot.recordWaitTick();
            metrics.onBlockedTick(tick);
            if (robot.blockedStreak() >= config.deadlockThreshold) {
                resolveDeadlock(robot, occupancy);
            }
        }

        // 경로를 다 쓴 로봇은 목표에 도착한 것이다
        for (Robot robot : robots) {
            if (!robot.hasPath() && robot.actionTicksLeft() == 0
                    && (robot.state() == RobotState.TO_SHELF || robot.state() == RobotState.TO_STATION)
                    && robot.position().equals(robot.target())) {
                arriveAtTarget(robot);
            }
        }
    }

    /**
     * 6. 교착 해소.
     *
     * <p>일정 시간 이상 전진하지 못한 로봇은 옆으로 한 칸 비켜서 상대가 지나갈 길을 연다.
     * 폭이 1칸인 통로에서 마주 본 두 로봇이 서로를 영원히 막는 상황을 깨기 위한 장치다.
     * 비켜설 자리가 없으면 경로만 버리고 다음 틱에 다시 계획한다.
     */
    private void resolveDeadlock(Robot robot, Map<Position, Robot> occupancy) {
        metrics.onDeadlock(tick);
        robot.resetBlockedStreak();
        robot.clearPath();
        if (planner.usesReservations()) {
            reservations.clearRobot(robot.id());
        }

        List<Position> escapes = new ArrayList<>();
        for (int[] d : DIRECTIONS) {
            Position candidate = robot.position().step(d[0], d[1]);
            if (warehouse.isWalkable(candidate) && !occupancy.containsKey(candidate)) {
                escapes.add(candidate);
            }
        }
        if (!escapes.isEmpty()) {
            Position escape = escapes.get(random.nextInt(escapes.size()));
            occupancy.remove(robot.position());
            robot.setPosition(escape);
            occupancy.put(escape, robot);
        }
    }

    /** 목표 칸에 도착했을 때의 상태 전이. */
    private void arriveAtTarget(Robot robot) {
        if (robot.state() == RobotState.TO_SHELF) {
            robot.setState(RobotState.PICKING);
            robot.startAction(config.pickTicks);
        } else if (robot.state() == RobotState.TO_STATION) {
            robot.setState(RobotState.DROPPING);
            robot.startAction(config.dropTicks);
        }
    }

    /** 5. 집기/하역 진행과 그에 따른 상태 전이. */
    private void progressActions() {
        for (Robot robot : robots) {
            if (robot.actionTicksLeft() == 0) {
                continue;
            }
            boolean finished = robot.tickAction();
            if (!finished) {
                continue;
            }
            if (robot.state() == RobotState.PICKING) {
                robot.setState(RobotState.TO_STATION);
                robot.clearPath();
            } else if (robot.state() == RobotState.DROPPING) {
                Order order = robot.currentOrder();
                order.markCompleted(tick);
                completedOrders.add(order);
                metrics.onOrderCompleted(order, tick);
                robot.setCurrentOrder(null);
                robot.setState(RobotState.IDLE);
                robot.clearPath();
            }
        }
    }

    // --------------------------------------------------------------- 접근자

    public void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            step();
        }
    }

    public void runToCompletion() {
        run(config.maxTicks);
    }

    public int tick() {
        return tick;
    }

    public Warehouse warehouse() {
        return warehouse;
    }

    public List<Robot> robots() {
        return robots;
    }

    public int pendingOrderCount() {
        return pendingOrders.size();
    }

    public List<Order> completedOrders() {
        return completedOrders;
    }

    public Metrics metrics() {
        return metrics;
    }

    public SimulationConfig config() {
        return config;
    }

    public PathPlanner planner() {
        return planner;
    }

    public TaskAllocator allocator() {
        return allocator;
    }

    /** UI 에서 실행 중 알고리즘을 바꿀 때 쓴다. 기존 예약과 경로를 모두 버린다. */
    public void setPlanner(PathPlanner planner) {
        this.planner = planner;
        reservations.clear();
        robots.forEach(Robot::clearPath);
    }

    public void setAllocator(TaskAllocator allocator) {
        this.allocator = allocator;
    }

    /** UI 에서 로봇 수를 실행 중 조절할 때 쓴다. */
    public void setRobotCount(int count) {
        if (count == robots.size()) {
            return;
        }
        if (count < robots.size()) {
            while (robots.size() > count) {
                Robot removed = robots.remove(robots.size() - 1);
                reservations.clearRobot(removed.id());
                if (removed.currentOrder() != null) {
                    pendingOrders.add(removed.currentOrder());
                }
            }
            return;
        }
        List<Position> free = new ArrayList<>(warehouse.walkableCells());
        robots.forEach(r -> free.remove(r.position()));
        Collections.shuffle(free, random);
        int nextId = robots.stream().mapToInt(Robot::id).max().orElse(-1) + 1;
        for (int i = 0; robots.size() < count && i < free.size(); i++) {
            robots.add(new Robot(nextId++, free.get(i)));
        }
    }
}
