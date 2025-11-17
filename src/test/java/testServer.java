import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.iss.server.Server;


/** 
 * this is a tester class to test the functionality of the server class. here we tests the latency, the FIFO and if queue works as expected
 */
public class testServer {
  public static void main(String[] arg) throws Exception {
   

    Server server = new Server("adress", 0342, 1);
    server.initAfterRegistration(1); 
    latencyTest(server);
    fifoTest(server);
    floodQueueTest(server); 
    try {
        server.shutDown();
        UnicastRemoteObject.unexportObject(server, true);
    } catch (Exception ignored) {}
    
  }


  private static void latencyTest(Server server) throws RemoteException{
    System.out.println("\n ====Starting the latency test!=====");
    long t0= System.nanoTime();
    List<Integer> k = server.getPopulationofCountry("Norway", 1);
    long t1= System.nanoTime();
    long msSame = TimeUnit.NANOSECONDS.toMillis(t1 - t0);
    System.out.println("Same-zone call -> " + msSame + " ms, result=" + k.get(0));

    long t2= System.nanoTime();
    List<Integer> k1 = server.getPopulationofCountry("Norway", 3);
    long t3= System.nanoTime();
    long msSame1 = TimeUnit.NANOSECONDS.toMillis(t3 - t2);
    System.out.println("Different-zone call -> " + msSame1 + " ms, result=" + k1.get(0));


  }
  private static void fifoTest(Server server) throws Exception {
        System.out.println("\n=== FIFO test (single worker) ===");
        ExecutorService pool = Executors.newFixedThreadPool(3);
        List<Integer> completionOrder = new CopyOnWriteArrayList<>();

        Callable<Integer> c1 = () -> {
            List<Integer> r = server.getNumberofCountriesMM(3, 100000, 800000, 1);
            completionOrder.add(1);
            return r.get(0);
        };
        Callable<Integer> c2 = () -> {
            List<Integer> r = server.getNumberofCountriesMM(3, 100000, 800000, 1);
            completionOrder.add(2);
            return r.get(0);
        };
        Callable<Integer> c3 = () -> {
            List<Integer> r = server.getNumberofCountriesMM(3, 100000, 800000, 1);
            completionOrder.add(3);
            return r.get(0);
        };

        // Stagger submissions slightly to preserve arrival order
        Future<Integer> f1 = pool.submit(c1);
        Thread.sleep(5);
        Future<Integer> f2 = pool.submit(c2);
        Thread.sleep(5);
        Future<Integer> f3 = pool.submit(c3);

        System.out.println("Results: " + f1.get() + ", " + f2.get() + ", " + f3.get());
        System.out.println("Completion order (should be [1, 2, 3]): " + completionOrder);

        pool.shutdownNow();


    }

    private static void floodQueueTest(Server server) throws Exception {
    System.out.println("\n=== Flood queue with 10 tasks ===");
    final int N = 10;

    ExecutorService pool = Executors.newFixedThreadPool(N);
    CountDownLatch ready = new CountDownLatch(N);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<List<Integer>>> futures = new ArrayList<>(N);

    // Launch N tasks that wait on a latch so they enqueue together after the 80ms
    for (int i = 0; i < N; i++) {
        futures.add(pool.submit(() -> {
            ready.countDown();          // signal this task is ready
            start.await();              // wait for the common start
            // same-zone (clientZone = server.zone) to keep the delay uniform (80 ms)
            return server.getNumberofCountriesMM(3, 100000, 800000, /*clientZone=*/server.zoneNumber());
        }));
    }

    // Make sure all threads are ready, then release them simultaneously
    ready.await();
    start.countDown();

    // Wait for all to finish (ensures the worker drains the queue)
    for (Future<List<Integer>> f : futures) { f.get(); }
    pool.shutdownNow();

    System.out.println("Flood finished. Check your queue log CSV for the ENQUEUE/DEQUEUE staircase.");
}


}
