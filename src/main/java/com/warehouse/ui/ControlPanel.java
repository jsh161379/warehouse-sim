package com.warehouse.ui;

import com.warehouse.alloc.GreedyAllocator;
import com.warehouse.alloc.HungarianAllocator;
import com.warehouse.core.SimulationEngine;
import com.warehouse.planning.SimpleAStar;
import com.warehouse.planning.SpaceTimeAStar;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * 실행 제어 패널.
 *
 * <p>로봇 수 슬라이더를 움직이며 창고가 막히는 지점을 실시간으로 관찰하는 것이
 * 이 시뮬레이터의 핵심 사용 경험이다.
 */
public final class ControlPanel extends VBox {

    public ControlPanel(SimulationEngine engine,
                        WarehouseView view,
                        Runnable onToggleRun,
                        Consumer<Integer> onSpeedChange) {
        setSpacing(8);
        setPadding(new Insets(12));
        setStyle("-fx-background-color: #161c24;");
        setPrefWidth(260);

        Button runButton = new Button("일시정지 / 재개");
        runButton.setMaxWidth(Double.MAX_VALUE);
        runButton.setOnAction(e -> onToggleRun.run());

        Label robotCaption = caption("로봇 수");
        Label robotValue = new Label(String.valueOf(engine.robots().size()));
        robotValue.setStyle("-fx-text-fill: #e9ecef; -fx-font-weight: bold;");
        Slider robotSlider = new Slider(1, 60, engine.robots().size());
        robotSlider.setBlockIncrement(1);
        robotSlider.valueProperty().addListener((obs, oldValue, newValue) -> {
            int count = (int) Math.round(newValue.doubleValue());
            robotValue.setText(String.valueOf(count));
            engine.setRobotCount(count);
        });

        Label speedCaption = caption("실행 속도 (틱/초)");
        Slider speedSlider = new Slider(1, 60, 12);
        speedSlider.valueProperty().addListener((obs, oldValue, newValue) ->
                onSpeedChange.accept((int) Math.round(newValue.doubleValue())));

        Label plannerCaption = caption("경로 계획 알고리즘");
        ComboBox<String> plannerBox = new ComboBox<>();
        plannerBox.getItems().addAll("시공간 예약 A*", "단순 A* (충돌 미고려)");
        plannerBox.getSelectionModel().select(0);
        plannerBox.setMaxWidth(Double.MAX_VALUE);
        plannerBox.setOnAction(e -> {
            if (plannerBox.getSelectionModel().getSelectedIndex() == 0) {
                engine.setPlanner(new SpaceTimeAStar());
            } else {
                engine.setPlanner(new SimpleAStar());
            }
        });

        Label allocatorCaption = caption("작업 할당 알고리즘");
        ComboBox<String> allocatorBox = new ComboBox<>();
        allocatorBox.getItems().addAll("그리디 배정", "헝가리안 배정");
        allocatorBox.getSelectionModel().select(0);
        allocatorBox.setMaxWidth(Double.MAX_VALUE);
        allocatorBox.setOnAction(e -> {
            if (allocatorBox.getSelectionModel().getSelectedIndex() == 0) {
                engine.setAllocator(new GreedyAllocator());
            } else {
                engine.setAllocator(new HungarianAllocator());
            }
        });

        CheckBox heatmapBox = new CheckBox("혼잡도 히트맵");
        heatmapBox.setStyle("-fx-text-fill: #e9ecef;");
        heatmapBox.setOnAction(e -> view.setShowHeatmap(heatmapBox.isSelected()));

        CheckBox pathBox = new CheckBox("계획 경로 표시");
        pathBox.setSelected(true);
        pathBox.setStyle("-fx-text-fill: #e9ecef;");
        pathBox.setOnAction(e -> view.setShowPaths(pathBox.isSelected()));

        getChildren().addAll(
                runButton,
                robotCaption, new HBox(8, robotSlider, robotValue),
                speedCaption, speedSlider,
                plannerCaption, plannerBox,
                allocatorCaption, allocatorBox,
                heatmapBox, pathBox,
                legend()
        );
    }

    private Label caption(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #8d99ae; -fx-font-size: 11px;");
        return label;
    }

    private VBox legend() {
        VBox box = new VBox(2);
        box.setPadding(new Insets(10, 0, 0, 0));
        box.getChildren().add(caption("범례"));
        String[] items = {
                "하늘색 - 선반으로 이동",
                "주황색 - 물건 운반 중",
                "노란색 - 집기/하역 중",
                "회색 - 대기",
                "빨간색 - 앞이 막힘"
        };
        for (String item : items) {
            Label label = new Label(item);
            label.setStyle("-fx-text-fill: #adb5bd; -fx-font-size: 11px;");
            box.getChildren().add(label);
        }
        return box;
    }
}
