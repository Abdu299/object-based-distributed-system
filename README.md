## Overview

This project implements an **object-based distributed system in Java** using **Java RMI (Remote Method Invocation)**.

The system follows a **client–proxy–server architecture**, where clients send requests to remote servers through a proxy. The proxy is responsible for discovering available servers and distributing requests between them based on their current workload.

The project demonstrates important distributed-system concepts such as:

- Java RMI and remote communication
- Client–server architecture
- Proxy-based server selection
- Load balancing
- Server zones
- Client-side and server-side caching
- Cache replacement strategies
- Performance testing and comparison

Different system configurations are tested to study how caching and request distribution affect response time and overall performance.

# User Guide

## Plots

## No cache T=20ms

![image](img/server-zone1_queue_nocache_20.png)

![image](img/naive_server_turnaround_20.png)


## No cache T=50ms

![image](img/server-zone1_queue_nocache_50.png)

![image](img/naive_server_turnaround_50.png)

## Server cache T=20ms

![image](img/server-zone1_queue_servercache_20.png)

![image](img/server_cache_turnaround_20.png)

## Server cache T=50ms

![image](img/server-zone1_queue_servercache_50.png)

![image](img/server_cache_turnaround_50.png)

## Client cache T=20ms

![image](img/server-zone1_queue_clientcache_20.png)

![image](img/client_cache_turnaround_20.png)

## Client cache T=50ms

![image](img/server-zone1_queue_clientcache_50.png)

![image](img/client_cache_turnaround_50.png)


## Build

```bash
make
```

Clean

```bash
make clean
```

## Quick run

```bash
make run
```

or

```bash
./run.sh
```

## Manual run

### Start proxy

```bash
java -jar target/proxy.jar
```

### Start server

No cache

```bash
java -jar target/server.jar
```

With server cache

```bash
java -jar target/server.jar --server-cache --server-cache-policy=oldest --server-cache-capacity=150
```

### Run client

Naive

```bash
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt
```

Server cache announced to client

```bash
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt --server-cache
```

Client cache enabled

```bash
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt 50 --client-cache --client-cache-policy=oldest --client-cache-capacity=45
```

T equals 20

```bash
java -jar target/client.jar 127.0.0.1 1099 exercise_1_input.txt 20 ...
```

## Output files

Naive  -> `naive_server.txt`
Server cache -> `server_cache.txt`
Client cache -> `client_cache.txt`

## Printscreens

![image](img/screenshot_client.png)

![image](img/screenshot_server.png)