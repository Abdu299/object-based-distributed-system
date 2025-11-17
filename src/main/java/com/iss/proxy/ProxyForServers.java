package com.iss.proxy;
import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Server API.
 * 
 * RMI interface for servers to connect with the proxy.
 * Servers call registerServer(...) when they start up to register with the proxy. 
 **/
public interface ProxyForServers extends Remote {
    /** 
     * Server wil call this method when it starts up to register itself with the proxy.
     * @param host IP/hostname where the servers RMI-registry runs
     * @param registryPort Port for the servers RMI-registry
     * @return Registration(serverId, assignedZone)
     */

    // Server says: "Hi, I'm starting up. Please register me and assign a zone."
    Registration registerServer(String host, int registryPort) throws RemoteException;

}
