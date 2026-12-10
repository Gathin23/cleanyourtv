package dev.mpauwels.releases;

import static org.junit.Assert.assertEquals;

import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A full read that is still queued behind another read when its screen generation ends is dropped, not sent.
 * Drives the real reload() and onPause() and the real single-thread executor; a local server counts the reads.
 * Android's own classes are stubs here (unitTests.returnDefaultValues), so main-thread posts never run.
 */
public class QueuedReadTest {
    private ServerSocket server;
    private final AtomicInteger calendarReads = new AtomicInteger();
    private File dir;
    private Screen screen;
    private CountDownLatch hold;

    /** The activity, with its files in a temp folder. */
    public static class Screen extends MainActivity {
        File files;

        @Override
        public File getFilesDir() {
            return files;
        }
    }

    @Before
    public void setUp() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread serve = new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket s = server.accept()) {
                    String path = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)).readLine().split(" ")[1];
                    if (path.contains("/calendar")) calendarReads.incrementAndGet();
                    byte[] body = (path.contains("/queue") ? "{\"totalRecords\":0,\"records\":[]}" : "[]").getBytes(StandardCharsets.UTF_8);
                    OutputStream out = s.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + body.length
                            + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    out.write(body);
                    out.flush();
                } catch (Exception e) {
                    // closed by tearDown
                }
            }
        });
        serve.setDaemon(true);
        serve.start();
        dir = Files.createTempDirectory("releases").toFile();
        String url = "http://127.0.0.1:" + server.getLocalPort();
        Files.write(new File(dir, Config.FILE).toPath(),
                ("{\"radarr\":{\"url\":\"" + url + "\",\"key\":\"k\"}}").getBytes(StandardCharsets.UTF_8));

        screen = new Screen();
        screen.files = dir;
        set("date", new TextView(null));
        for (String name : new String[] {"added", "today", "coming", "going", "blocked"}) set(name, column());
        // Hold the worker, so that the reads below queue up behind it.
        hold = new CountDownLatch(1);
        net().execute(() -> {
            try {
                hold.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    @After
    public void tearDown() throws Exception {
        hold.countDown();
        net().shutdownNow();
        server.close();
        for (File f : dir.listFiles()) f.delete();
        dir.delete();
    }

    @Test public void onlyTheCurrentOfThreeQueuedReadsIsSent() throws Exception {
        call("reload");
        call("onPause");
        call("reload");
        call("onPause");
        call("reload");
        assertEquals(1, drain());
    }

    @Test public void aReadQueuedBeforePauseIsNotSent() throws Exception {
        call("reload");
        call("onPause");
        assertEquals(0, drain());
    }

    @Test public void theCurrentReadIsSent() throws Exception {
        call("reload");
        assertEquals(1, drain());
    }

    /** Lets the worker go, waits until it has run everything queued, and returns the full reads that were sent. */
    private int drain() throws Exception {
        hold.countDown();
        CountDownLatch done = new CountDownLatch(1);
        net().execute(done::countDown);
        if (!done.await(20, TimeUnit.SECONDS)) throw new AssertionError("the worker did not finish");
        return calendarReads.get();
    }

    private ExecutorService net() throws Exception {
        Field f = MainActivity.class.getDeclaredField("net");
        f.setAccessible(true);
        return (ExecutorService) f.get(screen);
    }

    private void set(String name, Object value) throws Exception {
        Field f = MainActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(screen, value);
    }

    private Object column() throws Exception {
        Class<?> type = Class.forName(MainActivity.class.getName() + "$Column");
        Constructor<?> make = type.getDeclaredConstructor();
        make.setAccessible(true);
        Object c = make.newInstance();
        for (String name : new String[] {"rows", "foot"}) {
            Field f = type.getDeclaredField(name);
            f.setAccessible(true);
            f.set(c, new LinearLayout(null));
        }
        Field count = type.getDeclaredField("count");
        count.setAccessible(true);
        count.set(c, new TextView(null));
        return c;
    }

    private void call(String name) throws Exception {
        Method m = MainActivity.class.getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(screen);
    }
}
