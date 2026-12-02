package com.studyos.tools;

import com.studyos.Launcher;
import com.studyos.ui.MainShellView;
import com.studyos.ui.StudyOSApp;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Regenerates the README screenshots. Starts Study OS on its sample data,
 * opens a few screens, saves each one as a PNG and exits. Run it from an
 * empty folder (it creates studyos_data/ there) with the output folder as
 * the only argument.
 */
public final class Screenshots {
    private static final Deque<Runnable> steps = new ArrayDeque<>();

    public static void main(String[] args) {
        File outDir = new File(args.length > 0 ? args[0] : "docs");
        outDir.mkdirs();
        Launcher.bootstrapApplication();
        Platform.startup(() -> {
            Stage stage = new Stage();
            new StudyOSApp().start(stage);
            MainShellView shell = (MainShellView) stage.getScene().getRoot();
            steps.add(() -> save(stage.getScene(), new File(outDir, "dashboard.png")));
            steps.add(shell::goToSubjects);
            steps.add(() -> save(stage.getScene(), new File(outDir, "subjects.png")));
            steps.add(() -> shell.goToCalendar(LocalDate.now()));
            steps.add(() -> save(stage.getScene(), new File(outDir, "calendar.png")));
            steps.add(() -> shell.goToExams(null));
            steps.add(() -> save(stage.getScene(), new File(outDir, "exams.png")));
            steps.add(() -> { stage.close(); Platform.exit(); System.exit(0); });
            next();
        });
    }

    private static void next() {
        Runnable step = steps.poll();
        if (step == null) return;
        step.run();
        PauseTransition pause = new PauseTransition(Duration.millis(1200));
        pause.setOnFinished(e -> next());
        pause.play();
    }

    private static void save(Scene scene, File file) {
        WritableImage image = scene.snapshot(null);
        int w = (int) image.getWidth(), h = (int) image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                out.setRGB(x, y, reader.getArgb(x, y));
        try {
            ImageIO.write(out, "png", file);
            System.out.println("saved " + file + " (" + w + "x" + h + ")");
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }
}
