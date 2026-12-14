package cat.patinet.registre;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Punts GPS de la gravació en curs. Es guarden en memòria i en un fitxer,
 * perquè no es perdin si el sistema tanca l'app mentre es grava.
 * Cada punt és un text JSON: [lat, lon, altitud|null, temps_ms, velocitat_kmh|null, precisió_m]
 */
final class TrackStore {
    private static final List<String> points = new ArrayList<>();
    private static boolean loaded = false;

    private TrackStore() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "track.jsonl");
    }

    private static void load(Context c) {
        if (loaded) return;
        loaded = true;
        points.clear();
        File f = file(c);
        if (!f.exists()) return;
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isEmpty()) points.add(line);
            }
        } catch (IOException ignored) {
        }
    }

    static synchronized void add(Context c, String json) {
        load(c);
        points.add(json);
        try (FileWriter w = new FileWriter(file(c), true)) {
            w.write(json);
            w.write('\n');
        } catch (IOException ignored) {
        }
    }

    static synchronized String since(Context c, int from) {
        load(c);
        StringBuilder sb = new StringBuilder("[");
        for (int i = Math.max(0, from); i < points.size(); i++) {
            if (sb.length() > 1) sb.append(',');
            sb.append(points.get(i));
        }
        return sb.append(']').toString();
    }

    static synchronized int size(Context c) {
        load(c);
        return points.size();
    }

    static synchronized void clear(Context c) {
        points.clear();
        loaded = true;
        //noinspection ResultOfMethodCallIgnored
        file(c).delete();
    }
}
