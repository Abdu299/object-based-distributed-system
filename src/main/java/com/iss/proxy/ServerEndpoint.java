package com.iss.proxy;

import java.io.Serializable;

/**
 * Describes where the client should connect after the proxy has load balanced.
 * Sent from proxy to client via RMI (and serialized).
 */
public class ServerEndpoint implements Serializable {

    public final String host;
    public final int port;
    public final int serverId;
    public final int zoneAssigned;

    public ServerEndpoint(String host, int port, int serverId, int zoneAssigned) {
        
        this.host = host;
        this.port = port;
        this.serverId = serverId;
        this.zoneAssigned = zoneAssigned;
    }

    @Override public String toString() {
        return "ServerEndpoint{host='%s', port=%d, serverId=%d, zone=%d}".formatted(host, port, serverId, zoneAssigned);
    }
}