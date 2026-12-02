package com.warehouse;

import com.warehouse.alloc.GreedyAllocator;
import com.warehouse.core.SimulationConfig;
import com.warehouse.core.SimulationEngine;
import com.warehouse.planning.SpaceTimeAStar;
import com.warehouse.ui.ControlPanel;
import com.warehouse.ui.StatsPanel;
import com.warehouse.ui.WarehouseView;
import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

/**
 * 다중 로봇 물류창고 시뮬레이터 진입점.
 *
 * <p>시뮬레이션 자체는 {@link SimulationEngine} 이 전부 담당하고,
 * 여기서는 일정 간격으로 {@code step()} 을 호출하고 화면을 다시 그리는 일만 한다.
 */
public final class Main extends Application {

    private static final double CELL_PIXELS = 24;

    private SimulationEngine engine;
    private WarehouseView view;
    private StatsPanel stats;

    private boolean running = true;
    private int ticksPerSecond = 12;
    private long lastStepNanos = 0;

    @Override
    public void start(Stage stage) {
        SimulationConfig config = new SimulationConfig();
        config.robotCount = 12;
        config.orderArrivalRate = 0.35;
        config.warmupTicks = 0; // UI 에서는 처음부터 지표를 보여 준다

        engine = new SimulationEngine(config, new SpaceTimeAStar(), new GreedyAllocator());

        view = new WarehouseView(engine,
                config.width * CELL_PIXELS,
                config.height * CELL_PIXELS);
        stats = new StatsPanel(engine);
        ControlPanel controls = new ControlPanel(engine, view,
                () -> running = !running,
                tps -> ticksPerSecond = tps);

        BorderPane root = new BorderPane();
        root.setCenter(view);
        root.setLeft(controls);
        root.setRight(stats);
        root.setStyle("-fx-background-color: #11161d;");

        Scene scene = new Scene(root);
        scene.setFill(Color.web("#11161d"));

        stage.setTitle("다중 로봇 물류창고 시뮬레이터");
        stage.setScene(scene);
        stage.show();

        startLoop();
    }

    private void startLoop() {
        new AnimationTimer() {
            @Override
            public void handle(long now) {
                long interval = 1_000_000_000L / Math.max(1, ticksPerSecond);
                if (running && now - lastStepNanos >= interval) {
                    engine.step();
                    lastStepNanos = now;
                }
                view.render();
                stats.refresh();
            }
        }.start();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
