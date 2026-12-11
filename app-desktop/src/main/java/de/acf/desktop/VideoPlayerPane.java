package de.acf.desktop;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaException;
import javafx.scene.media.MediaPlayer;
import javafx.scene.media.MediaView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Spielt ein fertiges Video in der App ab (JavaFX Media, H.264/AAC). Ist die Wiedergabe auf dem
 * System nicht möglich, erscheint eine verständliche Meldung; „Mit Standardplayer öffnen“
 * funktioniert immer.
 */
final class VideoPlayerPane extends VBox {

    private static final Logger LOG = LoggerFactory.getLogger(VideoPlayerPane.class);
    static final double HEIGHT = 480;

    private final MediaView view = new MediaView();
    private final StackPane screen = new StackPane();
    private final Label status = Ui.muted("");
    private final Button play = new Button("▶ Abspielen");
    private final Button stop = new Button("■ Stopp");
    private MediaPlayer player;

    VideoPlayerPane(AppServices.Opener opener, Path video, Path report) {
        super(10);
        getStyleClass().add("player");
        setId("videoplayer");
        view.setPreserveRatio(true);
        view.setFitHeight(HEIGHT);
        screen.getStyleClass().add("player-screen");
        screen.setMinSize(HEIGHT * 9 / 16, HEIGHT);
        screen.setMaxSize(HEIGHT * 9 / 16, HEIGHT);
        screen.getChildren().add(view);

        play.setId("video-abspielen");
        play.setOnAction(e -> togglePlay());
        stop.setOnAction(e -> {
            if (player != null) {
                player.stop();
                play.setText("▶ Abspielen");
            }
        });
        Button external = new Button("Mit Standardplayer öffnen");
        external.setId("video-extern");
        external.getStyleClass().add("accent");
        external.setOnAction(e -> opener.open(video.toUri().toString()));
        Button folder = new Button("Ordner öffnen");
        folder.setId("ordner-oeffnen");
        folder.setOnAction(e -> opener.open(video.getParent().toUri().toString()));
        Button qa = new Button("QA-Bericht öffnen");
        qa.setOnAction(e -> opener.open(report.toUri().toString()));
        HBox controls = new HBox(8, play, stop);
        controls.setAlignment(Pos.CENTER_LEFT);
        HBox open = new HBox(8, external, folder, qa);
        open.setAlignment(Pos.CENTER_LEFT);
        Label file = Ui.muted("Datei: " + video.toAbsolutePath());
        getChildren().addAll(screen, controls, status, open, file);
        load(video);
    }

    private void load(Path video) {
        try {
            Media media = new Media(video.toUri().toString());
            player = new MediaPlayer(media);
            player.setOnError(() -> unavailable(player.getError()));
            media.setOnError(() -> unavailable(media.getError()));
            player.setOnEndOfMedia(() -> {
                player.stop();
                play.setText("▶ Abspielen");
            });
            view.setMediaPlayer(player);
        } catch (MediaException | UnsupportedOperationException | IllegalArgumentException e) {
            unavailable(e);
        }
    }

    private void togglePlay() {
        if (player == null) {
            return;
        }
        if (player.getStatus() == MediaPlayer.Status.PLAYING) {
            player.pause();
            play.setText("▶ Abspielen");
        } else {
            player.play();
            play.setText("❚❚ Pause");
        }
    }

    private void unavailable(Exception error) {
        LOG.warn("Wiedergabe in der App nicht möglich: {}", error == null ? "unbekannt" : error.getMessage());
        Fx.later(() -> {
            player = null;
            view.setMediaPlayer(null);
            play.setDisable(true);
            stop.setDisable(true);
            Label hint = Ui.text("Wiedergabe in der App auf diesem System nicht möglich.\n"
                    + "Bitte „Mit Standardplayer öffnen“ verwenden.");
            hint.getStyleClass().add("player-hint");
            screen.getChildren().setAll(hint);
            status.setText("Grund: " + (error == null ? "unbekannt" : error.getMessage()));
        });
    }

    /** Hält die Wiedergabe an und gibt den Player frei (beim Verlassen des Ergebnisses). */
    void dispose() {
        if (player != null) {
            player.dispose();
            player = null;
        }
    }

    boolean playable() {
        return player != null;
    }

    /** Aktuelle Abspielposition in Sekunden, -1 ohne Player (für Tests). */
    double position() {
        return player == null ? -1 : player.getCurrentTime().toSeconds();
    }
}
