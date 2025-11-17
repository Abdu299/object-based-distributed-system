package com.iss.proxy;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import com.iss.server.ServerInterface;


 /**
  *  "ProxyServer" class that acts as a load balancer between clients and servers.
  * - Receives registration from servers and assigns them a unique ID and zone.
  * - Receives requests from clients for a server endpoint based on their zone.
  * - Implements both ProxyForClients and ProxyForServers interfaces.
  * - Uses internal Entry class to keep track of registered servers.
  * - Load balancing strategy based on server load (queue length)
  * - Main method to start the proxy server.
  * - Uses RMI to communicate with servers and clients.
  * - Polls servers for their current load (queue length) every 18th assignment
  *   and when a server is registered.
  * 
  */
public class ProxyServer implements ProxyForClients, ProxyForServers {

    //Internally used to keep track of registered servers 
    private static class Entry {

        final int serverId;
        final String host;
        final int registryPort;
        volatile int zone;                 // given by proxy
        volatile int lastKnownQueue = 0;
        final AtomicInteger assignCounter = new AtomicInteger(0); // for every 18th assignment, poll

        // Create a new entry for a registered server
        Entry(int serverId, String host, int registryPort, int zone) {
            this.serverId = serverId;
            this.host = host;
            this.registryPort = registryPort;
            this.zone = zone;
        }
    }

    private final int zones; // totalt antall soner (med wrap around)
    private final AtomicInteger nextServerId = new AtomicInteger(1);
    private final Map<Integer, Entry> servers = new ConcurrentHashMap<>(); // serverId -> entry
    private final Map<Integer, List<Integer>> zoneToServerIds = new ConcurrentHashMap<>(); // zone -> serverIds
    private final AtomicInteger nextZone = new AtomicInteger(1); // for tildeling i stigende rekkefølge

    // Create a proxy that manages the given number of zones (must be >= 1)
    public ProxyServer(int zones) {
        if (zones < 1) throw new IllegalArgumentException("zones must be >= 1");
        this.zones = zones;
    }


    /* *********************** ProxyForServers API *************************
     * - Assign zone ascending, wrap around
     * - Create and store entry for server
     * - Map zone to server ID
     **/    
    //@Override
    public synchronized Registration registerServer(String host, int registryPort) throws RemoteException {
        int id = nextServerId.getAndIncrement();
        int assignedZone = nextZone.getAndUpdate(prev -> prev % zones + 1);
        Entry e = new Entry(id, host, registryPort, assignedZone);
        servers.put(id, e);
        zoneToServerIds.computeIfAbsent(assignedZone, z -> new ArrayList<>()).add(id);

        //  get current status from server
        new Thread(() -> pollServerStatus(e), "proxy-poll-on-register-s" + id).start();

        System.out.printf("[Proxy] Registered serverId=%d host=%s regPort=%d zone=%d%n",
                id, host, registryPort, assignedZone);
        return new Registration(id, assignedZone);
    }


    /* *********************** ProxyForClients *************************
     *  - Find effective zone 
     *  - Choose server
     *  - Every 18th assignment start a background thread to poll
     */
    @Override
    public synchronized ServerEndpoint getServerForZone(int clientZone) throws RemoteException {

        if (servers.isEmpty()) throw new RemoteException("No servers registered");
        int cz = normalizeZone(clientZone);

        // Find effective zone
        int effectiveZone = findEffectiveZone(cz);
        // Choose a server
        Entry chosen = chooseServer(effectiveZone);

        // Localy update load
        chosen.lastKnownQueue++; 

        // Every 18. assignment
        if (chosen.assignCounter.incrementAndGet() % 18 == 0) {
            final Entry toPoll = chosen;
            // start a background thread to poll
            new Thread(() -> pollServerStatus(toPoll), "proxy-poll-s" + toPoll.serverId).start();

        }

        return new ServerEndpoint(chosen.host, chosen.registryPort, chosen.serverId, chosen.zone);
    }

    /* *********************** Logic for choosing server ***********************
     * 1: if (same.lastKnownQueue < 18) return same;
     * 2: else: find server in other zones with queue < 18; if equal queue -> nearest clockwise
     * 3: if all are >= 18 -> use "same zone" anyway
     */
    private Entry chooseServer(int clientZone) {
        
        int cz = normalizeZone(clientZone);

        // Find effective zone: same zone if it has servers, otherwise nearest clockwise zone that has servers.
        int eff = zoneToServerIds.getOrDefault(cz, List.of()).isEmpty()
                ? nearestZoneWithServersClockwise(cz)
                : cz;
        if (eff == -1) return null;

        Entry same = serverInZone(eff);
        if (same == null) return null;

        // 1: if (same.lastKnownQueue < 18) return same;
        if (same.lastKnownQueue < 18) return same;

        // 2: else: find server in other zones with queue < 18; if equal queue -> nearest clockwise
        Entry best = null;
        int bestLoad = Integer.MAX_VALUE;
        int bestDist = Integer.MAX_VALUE;
        for (Entry e : servers.values()) {
            if (e.lastKnownQueue >= 18) continue;
            int dist = clockwiseDistance(cz, e.zone);
            if (e.lastKnownQueue < bestLoad || (e.lastKnownQueue == bestLoad && dist < bestDist)) {
                best = e; bestLoad = e.lastKnownQueue; bestDist = dist;
            }
        }
        if (best != null) {
            System.out.printf("[Proxy] rerouting from zone %d (load %d) to zone %d (load %d)%n",
                    same.zone,same.lastKnownQueue, best.zone , best.lastKnownQueue);
            return best;
        }

        // 3: if all are >= 18 -> use "same zone" anyway
        return same;
   }

    // Return any server in the given zone, or null if none
    private Entry serverInZone(int zone) {
        List<Integer> ids = zoneToServerIds.get(zone);
        if (ids == null || ids.isEmpty()) return null;
        return servers.get(ids.get(0)); // vi antar 1 server per sone
    }


    /** 
     * Find effective zone: same zone if it has servers, otherwise nearest clockwise zone that has servers. 
     * */
    private int findEffectiveZone(int clientZone) {
        List<Integer> same = zoneToServerIds.get(clientZone);

        if (same != null && !same.isEmpty()) return clientZone;
        int nearest = nearestZoneWithServersClockwise(clientZone);

        return (nearest != -1) ? nearest : clientZone; // fallback
    }


    /**
     * Find the nearest zone clockwise from 'from' that actually has servers.
     */
    private int nearestZoneWithServersClockwise(int from) {
        // Search clockwise up to 'zones' steps
        for (int step = 1; step <= zones; step++) {
            int z = normalizeZone(from + step);
            List<Integer> ids = zoneToServerIds.get(z);
            if (ids != null && !ids.isEmpty()) return z;
        }
        return -1;
    }

    // Clockwise distance from 'from' to 'to' in the list of zones
    private int clockwiseDistance(int from, int to) {

        from = normalizeZone(from);
        to = normalizeZone(to);
        if (from == to) return 0;
        int d = to - from;
        if (d < 0) d += zones;
        return d;
    }

    /**.
     * zone have to be in the range [1..zones]
     * Maps any z to the interval [1..zones]
     */
    private int normalizeZone(int z) {
        int base = (z - 1) % zones;  // z could be negative
        if (base < 0) base += zones; // non-negativ
        int m = base + 1;            // 1..zones
        return m;
    }

    /**
     * Poll the server for its current load status (queue length and zone).
     */
    private void pollServerStatus(Entry e) {
        try {
            // Lookup the servers RMI registry and get the server stub
            Registry reg = LocateRegistry.getRegistry(e.host, e.registryPort); // evt. e.registryPort hvis du heter det
            ServerInterface srv = (ServerInterface) reg.lookup("server"); // bytt navn hvis du binder noe annet

            // read status from the server
            int q = srv.waitingListSize();
            int z = srv.zoneNumber();

            // Update the proxy entry
            e.lastKnownQueue = q;
            e.zone = z;

        } catch (Exception ex) {
            // Could not reach server - assume very high load
            e.lastKnownQueue = 1000;
            System.err.printf("[Proxy] poll failed for s%d (%s:%d): %s%n",
                    e.serverId, e.host, e.registryPort, ex.toString());
        }
    }


    /**
     * Main method to start the proxy server.
     */
    public static void main(String[] args) throws Exception {

        int zones = args.length > 0 ? Integer.parseInt(args[0]) : 5;
        int proxyPort = args.length > 1 ? Integer.parseInt(args[1]) : 1099;

        ProxyServer impl = new ProxyServer(zones);

        // Export only once, and use the same stub for both interfaces
        java.rmi.Remote stub = UnicastRemoteObject.exportObject(impl, 0);

        Registry registry;
        try {
            registry = LocateRegistry.createRegistry(proxyPort);
        } catch (RemoteException e) {
            registry = LocateRegistry.getRegistry(proxyPort);
        }

        // Bind together as both interfaces
        registry.rebind("proxy-clients", (ProxyForClients) stub);
        registry.rebind("proxy-servers", (ProxyForServers) stub);

        System.out.println("[Proxy] up on port " + proxyPort + " zones=" + zones);
    } 

    /**
     *  Registration of new server with specified zone
     *  Thread-safe
     */
    /* NOT in use 
    public synchronized int registerServer(String host, int registryPort, int zone) throws RemoteException {

        // Create unique server ID
        int id = nextServerId.getAndIncrement();

        // Create and store entry for server
        Entry e = new Entry(id, host, registryPort, normalizeZone(zone));
        // add server for easy lookup
        servers.put(id, e);
        // Map zone to server ID
        zoneToServerIds.computeIfAbsent(e.zone, z -> new ArrayList<>()).add(id);

        System.out.printf("[Proxy] Registered serverId=%d host=%s regPort=%d zone=%d%n",
                id, host, registryPort, e.zone);
        return id;
    }
    */

}