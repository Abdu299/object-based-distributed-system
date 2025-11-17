package com.iss.proxy;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Client API.
 * 
 * RMI interface for clients to connect with the proxy.
 * Clients call getServerForZone(...) to get a server endpoint to use.
 */
public interface ProxyForClients extends Remote {

    // Client asks: "Im in zone clientZone. Which server should I use?"
    ServerEndpoint getServerForZone(int clientZone) throws RemoteException;
}

