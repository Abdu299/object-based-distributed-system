package com.iss.proxy;

import java.io.Serializable;

/**
 * Returned by ProxyForServers.registerServer(...).
 * Contains the servers assigned identity and zone
 * 
 * Neads to be serializable
 */
public class Registration implements Serializable {
    public final int serverId;
    public final int zone;

    // create a new Registration object
    public Registration(int serverId, int zone) {
        this.serverId = serverId;
        this.zone = zone;
    }

    // toString for easier reading in logs
    @Override public String toString() {
        return "Registration{serverId=%d, zone=%d}".formatted(serverId, zone);
    }
}
