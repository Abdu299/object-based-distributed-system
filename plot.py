# Simple plotting script for your assignment outputs.
# - Parses client output files (e.g., naive_server.txt, server_cache.txt)
#   to plot Turn-Around Time (TAT) vs Query Number.
# - Parses server queue logs (server-zone*.csv) to plot Queue Size vs Unix Timestamp.
#
# It saves PNGs next to the data (in /mnt/data).

import os, re, csv, glob
from pathlib import Path
import matplotlib.pyplot as plt

BASE = Path("./logs")

# ---------- Helpers ----------

def plot_turnaround(txt_path: Path):
    """Parse lines like '... (turnaround time: 127 ms, ... )' and plot TAT vs query index."""
    tat = []
    with txt_path.open("r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            m = re.search(r"turnaround time:\s*(\d+)\s*ms", line)
            if m:
                tat.append(int(m.group(1)))
    if not tat:
        print(f"[skip] No TAT values found in {txt_path.name}")
        return None

    # Make the plot
    plt.figure()
    plt.plot(range(1, len(tat)+1), tat, marker=".", linewidth=0)
    plt.xlabel("Query #")
    plt.ylabel("Turn-around time (ms)")
    plt.title(f"TAT vs Query # — {txt_path.name}")
    out = txt_path.with_suffix("").as_posix() + "_turnaround.png"
    plt.tight_layout()
    plt.savefig(out, dpi=150)
    plt.close()
    print(f"[ok] Saved: {out}")
    return out

def read_queue_csv(csv_path: Path):
    """Best-effort parser for server-zone*.csv produced by the Java logger.
       Expected formats (header optional):
       - ts,OP,queue
       - ts,queue
    """
    rows = []
    with csv_path.open("r", encoding="utf-8", errors="ignore") as f:
        r = csv.reader(f)
        for row in r:
            if not row or all((c.strip()=="" for c in row)):
                continue
            # Try to parse: ts = first col (int), queue = last col (int)
            try:
                ts = int(row[0].strip())
                q  = int(row[-1].strip())
                rows.append((ts, q))
            except Exception:
                # likely header or malformed; skip
                continue
    return rows

def plot_queue(csv_path: Path):
    rows = read_queue_csv(csv_path)
    if not rows:
        print(f"[skip] No rows parsed in {csv_path.name}")
        return None

    # Sort by timestamp in case
    rows.sort(key=lambda x: x[0])
    ts = [r[0] for r in rows]
    q  = [r[1] for r in rows]

    plt.figure()
    plt.plot(ts, q, marker=".", linewidth=0)
    plt.xlabel("Unix timestamp (ms)")
    plt.ylabel("Queue size")
    plt.title(f"Server queue — {csv_path.name}")
    out = csv_path.with_suffix("").as_posix() + "_queue.png"
    plt.tight_layout()
    plt.savefig(out, dpi=150)
    plt.close()
    print(f"[ok] Saved: {out}")
    return out

# ---------- Run for the sample files you've shared ----------

created = []

# Client outputs (turn-around time plots)
for txt in ["naive_server.txt", "server_cache.txt", "client_cache.txt"]:
    p = BASE / txt
    if p.exists():
        out = plot_turnaround(p)
        if out:
            created.append(out)
    else:
        print(f"[warn] Missing: {p.name}")

# Server queue logs (one graph per server)
for p in sorted(BASE.glob("server-zone*.csv")):
    out = plot_queue(p)
    if out:
        created.append(out)

created
