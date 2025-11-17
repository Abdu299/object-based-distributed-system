package com.iss.server;

import java.io.*;
import java.nio.file.*;

/** 
 * logs the actions of the server. it logs it to a csv of unix_ts_ms, the event and the queue size
 */
final class ServerLogger implements AutoCloseable {
    private final PrintWriter out;

    ServerLogger(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        this.out = new PrintWriter(new BufferedWriter(new FileWriter(file.toFile(), /*append=*/true)), true);
       
        if (file.toFile().length() == 0) {
            out.println("unix_ts_ms,event,queue_size");
        }
    }

    synchronized void logQueue(String event, int size) {
        long ts = System.currentTimeMillis();
        out.printf("%d,%s,%d%n", ts, event, size);
    }

    @Override
    public void close() { out.close(); }
}
