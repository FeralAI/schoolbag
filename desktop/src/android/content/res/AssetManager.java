package android.content.res;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

/** What App asks of Android, on the desktop: the app's assets are a folder. */
public final class AssetManager {
    private final File folder;

    public AssetManager(File folder) { this.folder = folder; }

    public InputStream open(String path) throws IOException { return Files.newInputStream(folder.toPath().resolve(path)); }
}
