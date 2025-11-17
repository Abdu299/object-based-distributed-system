

## ProxyServer, how to connect

```mermaid
sequenceDiagram
  autonumber
  participant S as Server
  participant SR as Server RMI Registry 
  participant PR as Proxy RMI Registry
  participant P as ProxyServer

  S->>SR: Export & bind "server"
  S->>PR: lookup("proxy-servers") → returns stub
  S->>P: RMI: registerServer(host, registryPort)
  activate P
  P->>P: assignedZone = nextZone % zones + 1
  P->>P: store Entry(host, port, zone)
  P-->>S: Registration(serverId, zone) object
  deactivate P
  S->>S: initAfterRegistration(zone)<br>  start worker + logger

  Note over P,S: Proxy polls server
  P-->>S: (async every 18th) pollServerStatus() func
  S-->>P: RMI: waitingListSize(), zoneNumber()
```

## Remote method invocation from client
```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant PR as Proxy RMI Registry
  participant P as ProxyServer
  participant SR as Server RMI Registry
  participant S as Server

  C->>PR: lookup("proxy-clients")
  C->>P: getServerForZone(zone)
  P-->>C: ServerEndpoint(host, port, zone)

  C->>SR: lookup("server")
  C->>S: getPopulation... / getNumber... 
  S-->>C: result (+ ev. exec/wait ms)
```

## Proxy load balancing
```mermaid
flowchart TD
  A["Client: getServerForZone(clientZone)"] --> B["normalizeZone(clientZone)"]
  B --> C{Is there a server the clientZone?}
  C -- Yes --> D[effectiveZone = clientZone]
  C -- No --> E["effectiveZone = Nearest zone with server (clockewise)"]
  D --> F{"queue(effectiveZone) < 18?"}
  E --> F
  F -- Yes --> R["Returns ServerEndpoint(effectiveZone)"]
  F -- No --> G["Find all zones for queue < 18"]
  G --> H{Find any?}
  H -- Yes --> I[Choose shortes queue;<br/>or clockewise nearest clientZone]
  I --> R
  H -- No --> J[All ≥ 18 → use <br/>server in effectiveZone anyway]
  J --> R
  R --> K[assignCounter++ for choosen server]
  K --> L{assignCounter % 18 == 0?}
  L -- Yes --> M["Start thread: pollServerStatus(valgt)"]
  L -- No --> N[End]
  M --> N[End]
```
