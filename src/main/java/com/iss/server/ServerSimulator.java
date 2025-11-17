package com.iss.server;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;

import com.iss.proxy.ProxyForServers;
import com.iss.proxy.Registration;
import com.iss.cache.Cache;
/** 
 * this class makes 5 differnt servers with 5 different zones and register them to the proxy.
 */

public class ServerSimulator {
   
    private static String HOST =                    "127.0.0.1";
    private static int[] SERVER_REG_PORTS =         {20002, 20003,20004,20005,20006};
    private static String PROXY_BINDING_NAME=       "proxy-servers";
    private static String PROXY_HOST=               "127.0.0.1";
    private static int PROXY_REG_PORT=              1099;

    //to hold the running servers
    private static class RunningServers{
        final Server server;
        final ServerInterface stub;
        final int regPort;
        final int serverId;
        final int zone;

        RunningServers(Server server, ServerInterface stub, int regPort, int serverId, int zone) {
            this.server = server;
            this.stub = stub;
            this.regPort = regPort;
            this.serverId = serverId;
            this.zone = zone;
        }
    }


    public static void main(String[] args) throws Exception {

        boolean cacheEnabled = false;
        String serverCachePolicy = "oldest";
        int serverCacheCapacity = 150;

        for (String arg : args) {
          if (arg.equals("--server-cache")) {
            cacheEnabled = true;
          } else if (arg.startsWith("--server-cache-policy=")) {
            serverCachePolicy = arg.split("=", 2)[1];
          } else if (arg.startsWith("--server-cache-capacity=")) {
            serverCacheCapacity = Integer.parseInt(arg.split("=", 2)[1]);
          }
        }

        Cache.Policy policy = serverCachePolicy == null ? Cache.Policy.OLDEST : Cache.Policy.valueOf(serverCachePolicy.trim().toUpperCase());
 
        // proxy stub
        Registry proxyReg = LocateRegistry.getRegistry(PROXY_HOST, PROXY_REG_PORT);
        ProxyForServers proxy = (ProxyForServers) proxyReg.lookup(PROXY_BINDING_NAME);
        List<RunningServers> running = new ArrayList<>();

        try{
            for( int regPort : SERVER_REG_PORTS){
                try {
                    LocateRegistry.createRegistry(regPort);
                    System.out.println("RMI registry started on " + regPort);
                    } 
                    catch (Exception e) {
                    System.out.println("Registry may already be running: " + e.getMessage());
                    }
                Server server = new Server(HOST, regPort, -1, 150, policy, cacheEnabled);
                ServerInterface stub = (ServerInterface) UnicastRemoteObject.exportObject(server, 0);

                Registry localReg = LocateRegistry.getRegistry(HOST, regPort);
                localReg.rebind("server", stub);
                System.out.printf("bound server at %s:%d as '%s'%n", HOST, regPort, "server");

                Registration reg = proxy.registerServer(HOST, regPort);
                System.out.printf("proxy registered: id=%d zone=%d for regPort=%d%n",reg.serverId, reg.zone, regPort);

                server.initAfterRegistration(reg.zone);
                running.add(new RunningServers(server, stub, regPort, reg.serverId, reg.zone));
            }
            Runtime.getRuntime().addShutdownHook(new Thread(()-> {
                System.out.println("trying to shout down the servers");
                
                for (RunningServers runs : running){
                    try{
                        runs.server.shutDown();
                        UnicastRemoteObject.unexportObject(runs.server, true);
                        System.out.printf("Sutdown server: adress=d%, portNumber=d%", runs.serverId, runs.regPort);

                    }catch(Exception ex){
                        System.out.println("Error sutting down server");
                    }

                }
            }
            ));
            System.out.println("All servers launched.");
            Thread.currentThread().join();


        }catch(Exception ex){
            System.out.println("Error: "+ ex);
            for (RunningServers rs : running) {
                try {
                    rs.server.shutDown();
                    UnicastRemoteObject.unexportObject(rs.server, true);
                } catch (Exception ignored) {}
            }
            throw ex;
        }
    }
    

}
