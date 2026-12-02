package com.warehouse.ui;

import com.warehouse.core.Metrics;
import com.warehouse.core.Robot;
import com.warehouse.core.RobotState;
import com.warehouse.core.SimulationEngine;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** 실시간 지표 패널. 엔진 상태를 읽어 텍스트로 표시한다. */
public final class StatsPanel extends VBox {

    private final SimulationEngine engine;

    private final Label tickLabel = value();
    private final Label plannerLabel = value();
    private final Label allocatorLabel = value();
    private final Label robotLabel = value();
    private final Label pendingLabel = value();
    private final Label completedLabel = value();
    private final Label throughputLabel = value();
    private final Label turnaroundLabel = value();
    private final Label blockedLabel = value();
    private final Label utilizationLabel = value();
    private final Label deadlockLabel = value();
    private final Label stateLabel = value();

    public StatsPanel(SimulationEngine engine) {
        this.engine = engine;
        setSpacing(2);
        setPadding(new Insets(12));
        setStyle("-fx-background-color: #161c24;");
        setPrefWidth(260);

        add("경과 틱", tickLabel);
        add("경로 계획", plannerLabel);
        add("작업 할당", allocatorLabel);
        separator();
        add("로봇 수", robotLabel);
        add("대기 주문", pendingLabel);
        add("완료 주문", completedLabel);
        separator();
        add("처리량 (건/100틱)", throughputLabel);
        add("평균 완료 시간", turnaroundLabel);
        add("막힘 비율", blockedLabel);
        add("로봇 가동률", utilizationLabel);
        add("교착 해소 횟수", deadlockLabel);
        separator();
        add("로봇 상태 분포", stateLabel);
    }

    private static Label value() {
        Label label = new Label("-");
        label.setStyle("-fx-text-fill: #e9ecef; -fx-font-size: 13px; -fx-font-weight: bold;");
        return label;
    }

    private void add(String caption, Label valueLabel) {
        Label title = new Label(caption);
        title.setStyle("-fx-text-fill: #8d99ae; -fx-font-size: 11px;");
        getChildren().addAll(title, valueLabel);
    }

    private void separator() {
        Label gap = new Label(" ");
        gap.setStyle("-fx-font-size: 6px;");
        getChildren().add(gap);
    }

    public void refresh() {
        Metrics m = engine.metrics();
        tickLabel.setText(String.valueOf(engine.tick()));
        plannerLabel.setText(engine.planner().name());
        allocatorLabel.setText(engine.allocator().name());
        robotLabel.setText(String.valueOf(engine.robots().size()));
        pendingLabel.setText(String.valueOf(engine.pendingOrderCount()));
        completedLabel.setText(String.valueOf(engine.completedOrders().size()));
        throughputLabel.setText(String.format("%.2f", m.throughputPer100Ticks()));
        turnaroundLabel.setText(String.format("%.1f 틱", m.averageTurnaround()));
        blockedLabel.setText(String.format("%.1f%%", m.blockedRatio() * 100));
        utilizationLabel.setText(String.format("%.1f%%", m.utilization() * 100));
        deadlockLabel.setText(String.valueOf(m.deadlockEvents()));

        int idle = 0;
        int toShelf = 0;
        int carrying = 0;
        int acting = 0;
        for (Robot robot : engine.robots()) {
            switch (robot.state()) {
                case IDLE -> idle++;
                case TO_SHELF -> toShelf++;
                case TO_STATION -> carrying++;
                case PICKING, DROPPING -> acting++;
                default -> {
                }
            }
        }
        stateLabel.setText(String.format("대기 %d / 이동 %d / 운반 %d / 작업 %d",
                idle, toShelf, carrying, acting));
    }
}
