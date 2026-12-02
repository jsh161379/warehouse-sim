package com.warehouse.ui;

import com.warehouse.core.CellType;
import com.warehouse.core.Metrics;
import com.warehouse.core.Order;
import com.warehouse.core.Position;
import com.warehouse.core.Robot;
import com.warehouse.core.RobotState;
import com.warehouse.core.SimulationEngine;
import com.warehouse.core.Warehouse;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.util.List;

/**
 * 창고 격자와 로봇을 그리는 캔버스.
 *
 * <p>엔진 상태를 읽어 그리기만 하고 시뮬레이션 로직은 전혀 갖지 않는다.
 * 로봇을 클릭하면 그 로봇의 계획 경로를 강조해, 왜 저렇게 돌아가는지 눈으로 확인할 수 있다.
 */
public final class WarehouseView extends Canvas {

    private final SimulationEngine engine;
    private boolean showHeatmap = false;
    private boolean showPaths = true;
    private Integer selectedRobotId = null;

    public WarehouseView(SimulationEngine engine, double width, double height) {
        super(width, height);
        this.engine = engine;
        setOnMouseClicked(event -> {
            Position clicked = toGrid(event.getX(), event.getY());
            selectedRobotId = engine.robots().stream()
                    .filter(r -> r.position().equals(clicked))
                    .map(Robot::id)
                    .findFirst()
                    .orElse(null);
            render();
        });
    }

    public void setShowHeatmap(boolean show) {
        this.showHeatmap = show;
    }

    public void setShowPaths(boolean show) {
        this.showPaths = show;
    }

    public Integer selectedRobotId() {
        return selectedRobotId;
    }

    private double cellSize() {
        Warehouse w = engine.warehouse();
        return Math.min(getWidth() / w.width(), getHeight() / w.height());
    }

    private Position toGrid(double px, double py) {
        double size = cellSize();
        return new Position((int) (px / size), (int) (py / size));
    }

    public void render() {
        GraphicsContext g = getGraphicsContext2D();
        Warehouse w = engine.warehouse();
        double size = cellSize();

        g.setFill(Palette.BACKGROUND);
        g.fillRect(0, 0, getWidth(), getHeight());

        drawCells(g, w, size);
        if (showHeatmap) {
            drawHeatmap(g, w, size);
        }
        drawTargets(g, size);
        if (showPaths) {
            drawPaths(g, size);
        }
        drawRobots(g, size);
    }

    private void drawCells(GraphicsContext g, Warehouse w, double size) {
        for (int y = 0; y < w.height(); y++) {
            for (int x = 0; x < w.width(); x++) {
                CellType type = w.cellAt(x, y);
                g.setFill(switch (type) {
                    case SHELF -> Palette.SHELF;
                    case STATION -> Palette.STATION;
                    case AISLE -> Palette.AISLE;
                });
                g.fillRect(x * size, y * size, size - 1, size - 1);
            }
        }
    }

    /** 혼잡도 히트맵. 어느 통로가 병목인지 한눈에 보여 준다. */
    private void drawHeatmap(GraphicsContext g, Warehouse w, double size) {
        Metrics metrics = engine.metrics();
        int[][] visits = metrics.visitCount();
        int max = 1;
        for (int[] row : visits) {
            for (int v : row) {
                max = Math.max(max, v);
            }
        }
        for (int y = 0; y < w.height(); y++) {
            for (int x = 0; x < w.width(); x++) {
                if (w.cellAt(x, y) == CellType.SHELF || visits[y][x] == 0) {
                    continue;
                }
                g.setFill(Palette.heat(visits[y][x] / (double) max));
                g.fillRect(x * size, y * size, size - 1, size - 1);
            }
        }
    }

    /** 각 로봇이 향하는 선반을 표시한다. */
    private void drawTargets(GraphicsContext g, double size) {
        for (Robot robot : engine.robots()) {
            Order order = robot.currentOrder();
            if (order == null || robot.state() != RobotState.TO_SHELF) {
                continue;
            }
            Position shelf = order.shelf();
            g.setFill(Palette.SHELF_TARGET);
            g.fillRect(shelf.x() * size, shelf.y() * size, size - 1, size - 1);
        }
    }

    private void drawPaths(GraphicsContext g, double size) {
        for (Robot robot : engine.robots()) {
            List<Position> path = robot.pathSnapshot();
            if (path.isEmpty()) {
                continue;
            }
            boolean selected = selectedRobotId != null && selectedRobotId == robot.id();
            if (selectedRobotId != null && !selected) {
                continue; // 특정 로봇을 고르면 그 경로만 본다
            }
            g.setStroke(selected ? Palette.SELECTED : Palette.PATH);
            g.setLineWidth(selected ? 2.5 : 1.0);
            g.setGlobalAlpha(selected ? 0.95 : 0.35);

            Position previous = robot.position();
            for (Position step : path) {
                g.strokeLine(previous.x() * size + size / 2, previous.y() * size + size / 2,
                        step.x() * size + size / 2, step.y() * size + size / 2);
                previous = step;
            }
            g.setGlobalAlpha(1.0);
        }
    }

    private void drawRobots(GraphicsContext g, double size) {
        g.setFont(Font.font(Math.max(8, size * 0.5)));
        g.setTextAlign(TextAlignment.CENTER);

        for (Robot robot : engine.robots()) {
            Color color = switch (robot.state()) {
                case IDLE -> Palette.ROBOT_IDLE;
                case TO_SHELF -> Palette.ROBOT_TO_SHELF;
                case TO_STATION -> Palette.ROBOT_CARRYING;
                case PICKING, DROPPING -> Palette.ROBOT_ACTING;
            };
            if (robot.blockedStreak() > 0) {
                color = Palette.ROBOT_BLOCKED;
            }

            double px = robot.position().x() * size;
            double py = robot.position().y() * size;
            g.setFill(color);
            g.fillOval(px + size * 0.12, py + size * 0.12, size * 0.76, size * 0.76);

            if (selectedRobotId != null && selectedRobotId == robot.id()) {
                g.setStroke(Palette.SELECTED);
                g.setLineWidth(2);
                g.strokeOval(px + size * 0.08, py + size * 0.08, size * 0.84, size * 0.84);
            }

            if (size >= 14) {
                g.setFill(Color.BLACK);
                g.fillText(String.valueOf(robot.id()), px + size / 2, py + size * 0.68);
            }
        }
    }
}
