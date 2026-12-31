package io.github.seandettmann.schoolbag;

import android.content.res.AssetManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Properties;
import javax.swing.SwingUtilities;

import io.github.seandettmann.schoolbag.core.Backdrops;
import io.github.seandettmann.schoolbag.core.Language;
import io.github.seandettmann.schoolbag.core.LoadListener;
import io.github.seandettmann.schoolbag.core.WordsSend;

/** Schoolbag in a window: Main FOLDER, the one with the art folder in it. The settings are kept there too. */
public final class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { start(new File(args[0])); } catch (Throwable e) { e.printStackTrace(); System.exit(1); }
        });
    }

    private static void start(File folder) throws Exception {
        AssetManager assets = new AssetManager(folder);
        File file = new File(folder, "settings.properties");
        Properties prefs = new Properties();
        // a damaged file is no reason not to start
        if (file.exists()) try (InputStream in = Files.newInputStream(file.toPath())) { prefs.load(in); } catch (IOException | IllegalArgumentException e) { e.printStackTrace(); }
        Window view = new Window(new File(folder, "art"));
        view.ui.appVersion = "desktop";
        view.ui.hideHud = !"false".equals(prefs.getProperty("hideHud"));
        for (String m : Backdrops.MODES) if (m.equals(prefs.getProperty("bgMode"))) view.ui.bgMode = m;
        view.ui.firstDone = "true".equals(prefs.getProperty("firstDone"));
        view.ui.loadDecks(prefs.getProperty("lineDecks", ""));
        view.ui.loadPictures(prefs.getProperty("pictureDecks", ""));
        Language language = new Language(Locale.getDefault().getLanguage());
        view.language = language;
        view.wordsLanguage = language.app();
        view.wordsIn = code -> App.words(assets, code);
        view.words = view.wordsIn.apply(view.wordsLanguage);
        Poller poller = view.poller = new Poller(view, language, new WordsSend(language, code -> App.strings(assets, code)));
        poller.keepHud = !view.ui.hideHud;
        Runnable save = () -> { synchronized (prefs) {
            prefs.setProperty("hideHud", String.valueOf(view.ui.hideHud));
            prefs.setProperty("bgMode", view.ui.bgMode);
            prefs.setProperty("firstDone", String.valueOf(view.ui.firstDone));
            prefs.setProperty("lineDecks", view.ui.saveDecks());
            prefs.setProperty("pictureDecks", view.ui.savePictures());
            Path fresh = new File(folder, "settings.new").toPath();   // never half a file in its place
            try {
                try (OutputStream out = Files.newOutputStream(fresh)) { prefs.store(out, null); }
                Files.move(fresh, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) { e.printStackTrace(); }
        } };
        view.onChange = () -> { poller.keepHud = !view.ui.hideHud; save.run(); };
        Runtime.getRuntime().addShutdownHook(new Thread(save));
        view.ui.launch.start(System.currentTimeMillis());
        view.appeared();
        view.open();
        new LoadListener(LoadListener.PORT, () -> view.post(view::isaacLoaded)).start();
        poller.start();
    }
}
