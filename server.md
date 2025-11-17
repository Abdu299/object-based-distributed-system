# RMI Proxy–Server–Client Flow (IN5020)

Below are compact Mermaid diagrams you can copy into a Mermaid viewer, VS Code (with Mermaid plugin), or GitHub Markdown preview. They show:

1. Server startup & registration
2. Client request via proxy & server
3. Proxy’s periodic load refresh from servers



## 1) Server startup & registration flow

```mermaid
sequenceDiagram
  autonumber
  participant SV as Server (impl)
  participant RN as RMI Registry (Server Host)
  participant RP as RMI Registry (Proxy Host)
  participant PX as Proxy (Load Balancer)

  Note over SV: new Server(serverHost, registryPort, -1)
  SV->>SV: exportObject(server, 0) ➜ stub
  SV->>RN: rebind(bindingName, stub)
  SV->>RP: getRegistry(proxyHost, proxyRegPort)
  SV->>PX: lookup("proxy-servers")
  SV->>PX: registerServer(serverHost, registryPort)
  PX-->>SV: Registration(zoneId, ok)
  Note over PX: Stores server entry (host, port, zone, load counters)
```

---

## 2) Client request via proxy & server

```mermaid
sequenceDiagram
  autonumber
  participant CL as Client
  participant RP as RMI Registry (Proxy Host)
  participant PX as Proxy
  participant RN as RMI Registry (Server Host)
  participant SV as Server

  CL->>RP: lookup("proxy-servers")
  CL->>PX: getServerFor(zone, method, args)
  

  CL->>RN: lookup(bindingName)
  CL->>SV: invoke(method, args) (remote)
  Note over SV: +80ms base latency (+X*30ms if cross-zone)
  SV->>SV: enqueue request (FIFO)
  SV->>SV: execute top of queue (single worker)
  SV-->>CL: result (with timings)
  CL->>CL: log output (turnaround, exec, wait, server#)
```

---

## 3) Proxy periodic load refresh

```mermaid
sequenceDiagram
  autonumber
  participant PX as Proxy
  participant SV as Server

  Note over PX: Per-server counter of assigned clients
  PX->>PX: After 18 assignments to SV
  PX->>SV: getLoad()/getQueueLength() (non-blocking thread)
  SV-->>PX: {queueLen, status}
  PX->>PX: Update routing view
```

---

