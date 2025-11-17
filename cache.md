```mermaid
flowchart TD
    A["Cache call (methodName, compute, rawArgs...)"] -->|"Create Key hashed (methodName + args)"| B{"Key in LinkedHashMap?"}
    B -->|"Yes"| C["Return cached value (print HIT)"]
    B -->|"No"| D["Invoke compute.call() (print MISS)"]
    D --> E{"Cache full?"}
    E -->|"Yes"| F["Evict eldest entry Policy: FIFO or OLDEST"]
    E -->|"No"| G["No eviction needed"]
    F --> H["Store result in cache"]
    G --> H
    H --> I["Return result"]
```
