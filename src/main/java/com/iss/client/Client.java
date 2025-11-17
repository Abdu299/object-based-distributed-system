
package com.iss.client;

import java.io.FileWriter;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.iss.proxy.ProxyForClients;
import com.iss.proxy.ServerEndpoint;
import com.iss.server.ServerInterface;
import com.iss.cache.Cache;


/**
 * - Reads command line: <proxyHost> <proxyPort> <inputFile> [Tms=50|20]
 * - Lookup RMI objetct named 'proxy-clients' from proxy. Returns a stub/proxy
 * - Schedule tasks with fixed T ms
 * - schedule the task to run after 'offset' ms (uses offset to add tasks in the
 * future)
 * - waits for all scheduled tasks to finish before exiting
 *
 */
public class Client {

  private static final Object FILE_LOCK = new Object();
  private static String OUTPUT_FILE = "naive_server.txt";
  private static final Pattern ZONE_PATTERN = Pattern.compile("Zone:(\\d+)\\s*$");

  private static Cache CLIENT_CACHE;

  public static void main(String[] args) {
    try {
      // Args: <proxyHost> <proxyPort> <inputFile> <T or flags>
      final String proxyHost = (args.length > 0) ? args[0] : "127.0.0.1";
      final int proxyPort    = (args.length > 1) ? Integer.parseInt(args[1]) : 1099;
      final String inputFile = (args.length > 2) ? args[2] : "exercise_1_input.txt";

      int T = 50;
      int optStart = 3;
      if (args.length > 3 && args[3].matches("\\d+")) {
        T = Integer.parseInt(args[3]);
        optStart = 4;
      }

      boolean clientCacheEnabled = false;
      int clientCacheCapacity = 45;
      String clientCachePolicy = "oldest";

      for (int i = optStart; i < args.length; i++) {
        String arg = args[i];
        if (arg.equals("--client-cache")) {
          clientCacheEnabled = true;
          OUTPUT_FILE = "client_cache.txt";
        } else if (arg.startsWith("--client-cache-policy=")) {
          clientCachePolicy = arg.split("=", 2)[1].toLowerCase();
        } else if (arg.startsWith("--client-cache-capacity=")) {
          clientCacheCapacity = Integer.parseInt(arg.split("=", 2)[1]);
        } else if (arg.equals("--server-cache")) {
          OUTPUT_FILE = "server_cache.txt";
        }
      }

      Cache.Policy policy = clientCachePolicy == null ? Cache.Policy.OLDEST
          : Cache.Policy.valueOf(clientCachePolicy.trim().toUpperCase());

      CLIENT_CACHE = new Cache(clientCacheCapacity, policy, "ClientCache", clientCacheEnabled);

      System.out.printf(
          "Proxy=%s:%d, Input=%s, T=%dms, ClientCache=%s, Policy=%s, Capacity=%d%n",
          proxyHost, proxyPort, inputFile, T, clientCacheEnabled, clientCachePolicy, clientCacheCapacity);

      // Lookup RMI objetct named 'proxy-clients' from proxy. Returns a stub/proxy
      java.rmi.registry.Registry preg = java.rmi.registry.LocateRegistry.getRegistry(proxyHost, proxyPort);
      com.iss.proxy.ProxyForClients proxy = (com.iss.proxy.ProxyForClients) preg.lookup("proxy-clients");

      // Empty output file (if it exists)
      try (java.io.FileWriter fw = new java.io.FileWriter(OUTPUT_FILE, false)) {
      }

      // Read input file and parse queries (ignore empty lines and lines starting with
      // '#')
      java.util.List<String> lines = java.nio.file.Files.readAllLines(
          java.nio.file.Path.of(inputFile), java.nio.charset.StandardCharsets.UTF_8);
      java.util.List<String> queries = new java.util.ArrayList<>();
      for (String l : lines) {
        String s = l.trim();
        if (s.isEmpty() || s.startsWith("#"))
          continue;
        queries.add(s);
      }

      // Start one thread per query, with T ms delay between each start
      java.util.List<Thread> launched = new java.util.ArrayList<>();
      int qnum = 0;
      for (String q : queries) {
        final int thisQ = ++qnum;
        final String query = q; // kopi til tråden

        Thread t = new Thread(() -> {
          handleTask(query, thisQ, proxy);
        }, "client-call-" + thisQ);

        t.start();
        launched.add(t);

        try {
          Thread.sleep(T);
        } catch (InterruptedException ignored) {
        }
      }

      // Wait for all threads to finish
      for (Thread t : launched) {
        try {
          t.join();
        } catch (InterruptedException ignored) {
        }
      }

      System.out.println("[Client] done.");

    } catch (Exception e) {
      System.err.println("[Client] fatal: " + e);
      e.printStackTrace(System.err);
    }
  }

  /**
   * Handle one query line from input file
   * - Remove trailing whitespace and extract zone ("Zone:#")
   * - Get server endpoint from proxy for this client zone
   * - Lookup the servers RMI registry and get the stub
   * - Parsering: Input file format: <method name> <arg1> <arg2> <arg3> <zone:#>
   * - Do the server call and measure turnaround (client side)
   * - switch on method name and call with args (strings)
   * - getPopulationofCountry(String country, int clientZone)
   * - getNumberofCities(String country, int threshold, String comp, int client
   * - getNumberofCountries(int citycount, int threshold, String comp, int
   * clientZone)
   * - getNumberofCountriesMM(int citycount, int minpopulation, int maxpopulation,
   * int clientZone)
   */
  private static void handleTask(String query, int qnum, ProxyForClients proxy) {

    try {
      // Remove trailing whitespace and extract zone ("Zone:#")
      final String original = query.trim();
      final int clientZone = extractZone(original);
      final String withoutZone = original.replaceFirst("\\s*Zone:\\d+\\s*$", "").trim();

      // Get server endpoint from proxy for this client zone
      final ServerEndpoint ep = proxy.getServerForZone(clientZone);
      // System.out.printf("[Client][q#%d] endpoint=%s%n", qnum, ep);

      // Lookup the servers RMI registry and get the stub
      final Registry serverReg = LocateRegistry.getRegistry(ep.host, ep.port);
      final ServerInterface srv = (ServerInterface) serverReg.lookup("server");

      // Parsering: Input file format: <method name> <arg1> <arg2> <arg3> <zone:#>
      final int sp = withoutZone.indexOf(' ');
      final String method = (sp < 0) ? withoutZone : withoutZone.substring(0, sp);
      final String argsPart = (sp < 0) ? "" : withoutZone.substring(sp + 1).trim();

      // Do the server call and measure turnaround (client side)
      long t0 = System.currentTimeMillis();
      String outputLine; // vi bygger hele output-strengen her

      // switch on method name and call with args (strings)
      // Return values are always List<Integer>:
      // List.of(valueInt, executionMs, waitingMs, turnaroundMs);
      switch (method) {
        case "getPopulationofCountry": {
          String country = argsPart;
          String normCountry = country.toLowerCase();

          List<Integer> result = CLIENT_CACHE.call(
              "getPopulationofCountry",
              () -> srv.getPopulationofCountry(country, clientZone),
              normCountry // key args
          );

          long t1 = System.currentTimeMillis();
          long turnaround = t1 - t0;
          outputLine = String.format(
              "%d %s (turnaround time: %d ms, execution time: %d ms, waiting time: %d ms, processed by Server %d)%n",
              result.get(0), original, turnaround, result.get(1), result.get(2), srv.zoneNumber());
          break;
        }

        case "getNumberofCities": {
          String[] toks = argsPart.split("\\s+");
          if (toks.length < 3)
            throw new IllegalArgumentException("Bad args for getNumberofCities: " + argsPart);
          String comp = toks[toks.length - 1];
          int threshold = Integer.parseInt(toks[toks.length - 2]);

          StringBuilder sb = new StringBuilder();
          for (int i = 0; i < toks.length - 2; i++) {
            if (i > 0)
              sb.append(' ');
            sb.append(toks[i]);
          }
          String country = sb.toString();
          boolean isMin = "min".equalsIgnoreCase(comp);

          List<Integer> result = CLIENT_CACHE.call(
              "getNumberofCities",
              () -> srv.getNumberofCities(country, threshold, comp, clientZone),
              country.toLowerCase(), threshold, isMin);

          long t1 = System.currentTimeMillis();
          long turnaround = t1 - t0;
          outputLine = String.format(
              "%d %s (turnaround time: %d ms, execution time: %d ms, waiting time: %d ms, processed by Server %d)%n",
              result.get(0), original, turnaround, result.get(1), result.get(2), srv.zoneNumber());
          break;
        }

        case "getNumberofCountries": {
          String[] toks = argsPart.split("\\s+");
          if (toks.length < 3)
            throw new IllegalArgumentException("Bad args for getNumberofCountries: " + argsPart);

          int citycount = Integer.parseInt(toks[0]);
          String comp;
          int threshold;
          if ("min".equalsIgnoreCase(toks[1]) || "max".equalsIgnoreCase(toks[1])) {
            comp = toks[1];
            threshold = Integer.parseInt(toks[2]);
          } else if ("min".equalsIgnoreCase(toks[2]) || "max".equalsIgnoreCase(toks[2])) {
            threshold = Integer.parseInt(toks[1]);
            comp = toks[2];
          } else {
            throw new IllegalArgumentException("Expected 'min' or 'max' in: " + argsPart);
          }
          boolean isMin = "min".equalsIgnoreCase(comp);

          List<Integer> result = CLIENT_CACHE.call(
              "getNumberofCountries",
              () -> srv.getNumberofCountries(citycount, threshold, comp, clientZone),
              citycount, threshold, isMin);

          long t1 = System.currentTimeMillis();
          long turnaround = t1 - t0;
          outputLine = String.format(
              "%d %s (turnaround time: %d ms, execution time: %d ms, waiting time: %d ms, processed by Server %d)%n",
              result.get(0), original, turnaround, result.get(1), result.get(2), srv.zoneNumber());
          break;
        }

        case "getNumberofCountriesMM": {
          String[] toks = argsPart.split("\\s+");
          if (toks.length < 3)
            throw new IllegalArgumentException("Bad args for getNumberofCountriesMM: " + argsPart);
          int citycount = Integer.parseInt(toks[0]);
          int minPop = Integer.parseInt(toks[1]);
          int maxPop = Integer.parseInt(toks[2]);

          List<Integer> result = CLIENT_CACHE.call(
              "getNumberofCountriesMM",
              () -> srv.getNumberofCountriesMM(citycount, minPop, maxPop, clientZone),
              citycount, minPop, maxPop);

          long t1 = System.currentTimeMillis();
          long turnaround = t1 - t0;
          outputLine = String.format(
              "%d %s (turnaround time: %d ms, execution time: %d ms, waiting time: %d ms, processed by Server %d)%n",
              result.get(0), original, turnaround, result.get(1), result.get(2), srv.zoneNumber());
          break;
        }

        default:
          throw new IllegalArgumentException("Unknown method: " + method);
      }

      // Append to outputfil
      // Append til outputfil (trådsikkert)
      synchronized (FILE_LOCK) {
        try (FileWriter fw = new FileWriter(OUTPUT_FILE, true)) {
          fw.write(outputLine);
        }
      }
      System.out.print(outputLine);

    } catch (Exception e) {
      System.err.printf("#%d failed for query: %s (%s)%n", qnum, query, e.toString());
    }
  }

  /**
   * - Use regex to find "Zone:#" at the end of the line
   */
  private static int extractZone(String q) {
    Matcher m = ZONE_PATTERN.matcher(q);
    if (!m.find())
      throw new IllegalArgumentException("Missing 'Zone:#' in: " + q);
    return Integer.parseInt(m.group(1));
  }
}
