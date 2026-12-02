package com.warehouse.alloc;

import com.warehouse.core.Order;
import com.warehouse.core.Robot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 헝가리안 알고리즘(Kuhn-Munkres) 기반 최적 배정.
 *
 * <p>로봇과 주문을 이분 그래프의 두 정점 집합으로 보고, 간선 비용을
 * 로봇 현재 위치에서 주문 접근 칸까지의 맨해튼 거리로 두면
 * "전체 이동거리 합이 최소가 되는 일대일 매칭"을 구하는 할당 문제가 된다.
 * 그리디가 주문 하나하나를 국소적으로 처리하는 것과 달리
 * 전역 최적해를 보장한다.
 *
 * <p>여기서는 최단 증가 경로(shortest augmenting path)를 쓰는 O(n^3) 구현을 사용한다.
 * 포텐셜 u, v 를 유지하며 감소 비용(reduced cost)이 음수가 되지 않도록 갱신하는 방식이라,
 * 비용 행렬을 반복해서 덮어쓰는 고전적 행렬 축약 방식보다 수치적으로 안정적이다.
 *
 * <p>로봇 수와 주문 수가 다른 직사각 행렬도 그대로 처리한다.
 * 행 수가 열 수보다 많으면 전치해서 계산한 뒤 결과를 되돌린다.
 */
public final class HungarianAllocator implements TaskAllocator {

    private static final int INF = Integer.MAX_VALUE / 4;

    @Override
    public List<Assignment> assign(List<Robot> idleRobots, List<Order> pendingOrders) {
        int robotCount = idleRobots.size();
        int orderCount = pendingOrders.size();
        if (robotCount == 0 || orderCount == 0) {
            return List.of();
        }

        // cost[로봇][주문]
        int[][] cost = new int[robotCount][orderCount];
        for (int i = 0; i < robotCount; i++) {
            Robot robot = idleRobots.get(i);
            for (int j = 0; j < orderCount; j++) {
                cost[i][j] = robot.position().manhattan(pendingOrders.get(j).accessPoint());
            }
        }

        boolean transposed = robotCount > orderCount;
        int[][] matrix = transposed ? transpose(cost) : cost;

        // match[열] = 그 열에 배정된 행. 미배정이면 -1.
        int[] matchByColumn = solve(matrix);

        List<Assignment> result = new ArrayList<>();
        for (int column = 0; column < matchByColumn.length; column++) {
            int row = matchByColumn[column];
            if (row < 0) {
                continue;
            }
            int robotIndex = transposed ? column : row;
            int orderIndex = transposed ? row : column;
            if (robotIndex < robotCount && orderIndex < orderCount) {
                result.add(new Assignment(idleRobots.get(robotIndex), pendingOrders.get(orderIndex)));
            }
        }
        return result;
    }

    /**
     * 최단 증가 경로 방식의 헝가리안 알고리즘.
     *
     * @param a 행 수 <= 열 수 인 비용 행렬
     * @return 길이가 열 수인 배열. index 는 열, 값은 그 열에 매칭된 행(없으면 -1).
     */
    private int[] solve(int[][] a) {
        int n = a.length;      // 행(적은 쪽)
        int m = a[0].length;   // 열(많은 쪽)

        int[] u = new int[n + 1];   // 행 포텐셜
        int[] v = new int[m + 1];   // 열 포텐셜
        int[] p = new int[m + 1];   // p[열] = 매칭된 행 (1-based, 0 이면 없음)
        int[] way = new int[m + 1]; // 증가 경로 복원용

        for (int i = 1; i <= n; i++) {
            p[0] = i;
            int j0 = 0;
            int[] minv = new int[m + 1];
            boolean[] used = new boolean[m + 1];
            Arrays.fill(minv, INF);

            // 행 i 에서 시작하는 증가 경로를 찾을 때까지 열을 하나씩 확장한다
            do {
                used[j0] = true;
                int i0 = p[j0];
                int delta = INF;
                int j1 = -1;

                for (int j = 1; j <= m; j++) {
                    if (used[j]) {
                        continue;
                    }
                    int cur = a[i0 - 1][j - 1] - u[i0] - v[j];
                    if (cur < minv[j]) {
                        minv[j] = cur;
                        way[j] = j0;
                    }
                    if (minv[j] < delta) {
                        delta = minv[j];
                        j1 = j;
                    }
                }

                // 포텐셜을 delta 만큼 옮겨 감소 비용을 0 이상으로 유지한다
                for (int j = 0; j <= m; j++) {
                    if (used[j]) {
                        u[p[j]] += delta;
                        v[j] -= delta;
                    } else {
                        minv[j] -= delta;
                    }
                }
                j0 = j1;
            } while (p[j0] != 0);

            // 찾은 증가 경로를 따라 매칭을 뒤집는다
            do {
                int j1 = way[j0];
                p[j0] = p[j1];
                j0 = j1;
            } while (j0 != 0);
        }

        int[] matchByColumn = new int[m];
        Arrays.fill(matchByColumn, -1);
        for (int j = 1; j <= m; j++) {
            if (p[j] > 0) {
                matchByColumn[j - 1] = p[j] - 1;
            }
        }
        return matchByColumn;
    }

    private int[][] transpose(int[][] a) {
        int[][] t = new int[a[0].length][a.length];
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[0].length; j++) {
                t[j][i] = a[i][j];
            }
        }
        return t;
    }

    @Override
    public String name() {
        return "헝가리안 배정";
    }
}
