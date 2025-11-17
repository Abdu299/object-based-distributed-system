package com.iss.server;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;

import com.iss.proxy.ProxyForServers;
import com.iss.proxy.Registration;
import com.iss.cache.Cache;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Paths;
import java.rmi.NotBoundException;

/**
 * the server class is where we make the servers and where the RMI methods are
 * the client calles the RMI methods to get the data
 * the class has a queue of the taskes, the taskes is exicuted in a FIFO order
 * 
 */

public class Server implements ServerInterface {

  // here i added constructor, here we call DataLoader, this is so the server have
  // the information it needs to be a server. here i added the dataset
  List<City> cities;
  private String adress;
  private int port;
  private int zone;

  private final BlockingQueue<ServerWork<?>> queue = new LinkedBlockingQueue<>();
  // the thread the client will use
  private Thread worker;

  private Boolean isRunning = false;
  private ServerLogger qlog;

  private final Cache cache;
  private final Cache.Policy policy;
  private final int capacity;

  public Server(String adress, int port, int zone, int capacity, Cache.Policy policy, boolean cacheEnabled)
      throws FileNotFoundException, IOException {
    super();
    DataLoader data = new DataLoader(
        "exercise_1_dataset.csv");

    this.cities = data.getListCities();
    this.adress = adress;
    this.zone = zone;
    this.port = port;

    this.capacity = capacity;
    this.policy = policy;
    this.cache = new Cache(capacity, policy, "ServerCache", cacheEnabled);
  }

  public Server(String adress, int port, int zone) throws FileNotFoundException, IOException {
    this(adress, port, zone, 150, Cache.Policy.OLDEST, true);
  }


  /** this method is called once after proxy registration
   * what it do is it sets the zone given from the proxy to the server, 
   * activates the logger and starts the worker thread
 */


  public synchronized void initAfterRegistration(int assignedZone) throws IOException {
    this.zone = assignedZone;

    // init logger now that we know zone
    qlog = new ServerLogger(Paths.get("logs", "server-zone" + zone + ".csv"));

    // start single worker
    isRunning = true;
    this.worker = new Thread(this::processLoop, "server-worker-z" + zone);
    this.worker.start();
  }
/** 
 * RMI methods that helps the proxy
 */
  @Override
  public int portNumber() throws RemoteException {
    return this.port;
  }

  @Override
  public int zoneNumber() throws RemoteException {
    return this.zone;
  }

  @Override
  public String adress() throws RemoteException {
    return this.adress;
  }

  // returns the legth of the queue
  @Override
  public int waitingListSize() throws RemoteException {
    return queue.size();
  }

  // shuts the running thread (the worker thread) down

  public void shutDown() {

    isRunning = false;

    worker.interrupt();
    try {
      qlog.close();
    } catch (Exception ignored) {
    }
  }

  public int Add(int num1, int num2) {
    return num1 + num2;
  }

  // here we prosess the taskes and log them
  private void processLoop() {
    while (isRunning) {
      try {
        @SuppressWarnings("unchecked")
        ServerWork<Object> w = (ServerWork<Object>) queue.take();

        // LOG: queue size after dequeue
        qlog.logQueue("DEQUEUE", queue.size());

        w.startExec = System.currentTimeMillis();
       Object value = w.execute.call(); // dose the actual query work

        //  simulate a bit of work
        try { 
          Thread.sleep(10);
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
        }

        w.finishExec = System.currentTimeMillis();
        w.result.complete(value);

      } catch (InterruptedException ie) {
        if (!isRunning)
          break;
        Thread.currentThread().interrupt();
      } catch (Exception ex) {
        System.err.println("Task failed (in server class, method runAll): " + ex.getMessage());
      }
    }
  }

  // the delays

  private long networkDelayMs(int clientZone) {
    if (clientZone == this.zone) {
      return 80L;
    }
    return 80L + 30L * clientZone;
  }

  // wraper to wrap the RMI calles in a serverWork class to prosess them later

  private List<Integer> submitIntStats(int clientZone, Callable<Integer> compute) throws RemoteException {
    try {
      Thread.sleep(networkDelayMs(clientZone));
      ServerWork<Integer> work = new ServerWork<>(compute);
      work.enqueuedAt = System.currentTimeMillis(); 
      queue.offer(work);

      // logging
      qlog.logQueue("ENQUEUE", queue.size());
      int value = work.result.get();
      int waitingMs = (int) (work.startExec - work.enqueuedAt);
      int executionMs = (int) (work.finishExec - work.startExec);

      return List.of(value, executionMs, waitingMs);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
      throw new RemoteException("Interrupted", ie);
    } catch (ExecutionException ee) {
      throw new RemoteException("Server work failed", ee.getCause());
    }
  }

  
  private List<Integer> submitLongStats(int clientZone, Callable<Long> compute) throws RemoteException {
    try {
      Thread.sleep(networkDelayMs(clientZone));
      ServerWork<Long> work = new ServerWork<>(compute);
      work.enqueuedAt = System.currentTimeMillis(); 
      queue.offer(work);

      // logging
      qlog.logQueue("ENQUEUE", queue.size());
      Long value = work.result.get();
      int waitingMs = (int) (work.startExec - work.enqueuedAt);
      int executionMs = (int) (work.finishExec - work.startExec);

      int valueInt = (value > Integer.MAX_VALUE) ? Integer.MAX_VALUE : Math.toIntExact(value);

      return List.of(valueInt, executionMs, waitingMs);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
      throw new RemoteException("Interrupted", ie);
    } catch (ExecutionException ee) {
      throw new RemoteException("Server work failed", ee.getCause());
    }
  }

  @Override
  public List<Integer> getPopulationofCountry(String countryName, int clientZone) throws RemoteException {
    // cache key: method + normalized args (avoid case-sensitivity issues)
    return submitLongStats(clientZone, () -> cache.call(
        "getPopulationofCountry",
        () -> cities.stream()
            .filter(c -> c.countryName.equalsIgnoreCase(countryName))
            .mapToLong(c -> c.population)
            .sum(),
        countryName.toLowerCase()));
  }

  @Override
  public List<Integer> getNumberofCities(String countryName, int threshold, String comp, int clientZone)
      throws RemoteException {
    final boolean isMin = "min".equalsIgnoreCase(comp);

    return submitIntStats(clientZone, () -> cache.call(
        "getNumberofCities",
        () -> (int) cities.stream()
            .filter(c -> c.countryName.equalsIgnoreCase(countryName)
                && (isMin ? threshold >= c.population : threshold <= c.population))
            .count(),
        countryName.toLowerCase(),
        threshold,
        isMin // normalized comp flag
    ));
  }

  @Override
  public List<Integer> getNumberofCountries(int citycount, int threshold, String comp, int clientZone)
      throws RemoteException {
    final boolean isMin = "min".equalsIgnoreCase(comp);

    return submitIntStats(clientZone, () -> cache.call(
        "getNumberofCountries",
        () -> {
          Map<String, Long> perCountry = new HashMap<>();
          for (City c : cities) {
            int p = c.population;
            if (isMin ? p >= threshold : p <= threshold) {
              perCountry.put(c.countryName, perCountry.getOrDefault(c.countryName, 0L) + 1);
            }
          }
          int countries = 0;
          for (long count : perCountry.values()) {
            if (count >= citycount)
              countries++;
          }
          return countries;
        },
        citycount,
        threshold,
        isMin));
  }

  @Override
  public List<Integer> getNumberofCountriesMM(int citycount, int minpopulation, int maxpopulation, int clientZone)
      throws RemoteException {
    return submitIntStats(clientZone, () -> cache.call(
        "getNumberofCountriesMM",
        () -> {
          Map<String, Long> perCountry = new HashMap<>();
          for (City c : cities) {
            int p = c.population;
            if (p >= minpopulation && p <= maxpopulation) {
              perCountry.put(c.countryName, perCountry.getOrDefault(c.countryName, 0L) + 1);
            }
          }
          int countries = 0;
          for (long count : perCountry.values()) {
            if (count >= citycount)
              countries++;
          }
          return countries;
        },
        citycount,
        minpopulation,
        maxpopulation));
  }

  public static void main(String[] args)
      throws FileNotFoundException, IOException, NotBoundException, InterruptedException {

    final String serverHost = (args.length > 0) ? args[0] : "127.0.0.1";
    final int registryPort = (args.length > 1) ? Integer.parseInt(args[1]) : 20001;
    final String proxyHost = (args.length > 2) ? args[2] : "127.0.0.1";
    final int proxyRegPort = (args.length > 3) ? Integer.parseInt(args[3]) : 1099;
    final String bindingName = (args.length > 4) ? args[4] : "server";

    // 1 Starting this server's own registry on registryPort
    try {
      LocateRegistry.createRegistry(registryPort);
      System.out.println("[Server] RMI registry started on " + registryPort);
    } catch (Exception e) {
      System.out.println("[Server] Registry may already be running: " + e.getMessage());
    }

    // 2 Create, export, and bind the server under bindingName
    Server server = new Server(serverHost, registryPort, -1);

    ServerInterface stub = (ServerInterface) UnicastRemoteObject.exportObject(server, 0);
    Registry localReg = LocateRegistry.getRegistry(serverHost, registryPort);
    localReg.rebind(bindingName, stub);
    System.out.printf("[Server] Bound as '%s' at %s:%d%n", bindingName, serverHost, registryPort);

    // 3 Lookup proxy and register this server
    Registry proxyReg = LocateRegistry.getRegistry(proxyHost, proxyRegPort);
    ProxyForServers proxy = (ProxyForServers) proxyReg.lookup("proxy-servers");
    Registration reg = proxy.registerServer(serverHost, registryPort);

    int assignedZone = reg.zone; // <-- fields from your Registration class
    int serverId = reg.serverId;

    System.out.printf("[Server] Registered with proxy -> id=%d, zone=%d%n", serverId, assignedZone);


    server.initAfterRegistration(assignedZone);

    // 4 shutdown
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      try {
        server.shutDown();
        UnicastRemoteObject.unexportObject(server, true);
        System.out.println("[Server] Shutdown complete.");
      } catch (Exception ignored) {
      }
    }));

    Thread.currentThread().join();
  }
}
