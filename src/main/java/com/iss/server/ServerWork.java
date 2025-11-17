package com.iss.server;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/** 
 * the class ServerWorker is the class that will hold the request that the client gave. the serevr Queue will have ServerWork classes
 * that will be executed.
 */

final class ServerWork<T> {
  
  final Callable<T> execute;
  final CompletableFuture<T> result = new CompletableFuture<>();
  long enqueuedAt;
  long startExec, finishExec;

  ServerWork(Callable<T> execute) {
    this.execute = execute;
    this.enqueuedAt = System.currentTimeMillis();
  }

}
