package io.github.abhaymhatre.marathipanchang;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The festival file that holidays/make.py writes into the app's assets. */
final class HolidayStore {
    private static final String FILE = "marathi.txt";

    private HolidayStore() { }

    static Holidays load(Context context) {
        try (InputStream in = context.getAssets().open(FILE)) {
            return Holidays.parse(read(in));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
