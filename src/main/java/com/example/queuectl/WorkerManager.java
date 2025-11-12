package com.example.queuectl;

import java.util.ArrayList;
import java.util.List;

/**
 * WorkerManager handles multiple Worker threads.
 * It can start, stop, and report on active worker threads.
 */
public class WorkerManager {
    private final List<Thread> workerThreads = new ArrayList<>();
    private final List<Worker> workerObjects = new ArrayList<>();
    private final JobStore store;
    private final ConfigStore config;

    public WorkerManager(JobStore store, ConfigStore config) {
        this.store = store;
        this.config = config;
    }

    /**
     * Starts N worker threads.
     */
    public synchronized void start(int count) {
        for (int i = 0; i < count; i++) {
            int id = workerThreads.size() + 1;
            Worker worker = new Worker(id, store, config);
            Thread thread = new Thread(worker, "worker-" + id);
            workerThreads.add(thread);
            workerObjects.add(worker);
            thread.start();
            System.out.println("✅ Started Worker-" + id);
        }
    }

    /**
     * Gracefully stops all active workers.
     */
    public synchronized void stopAll() {
        System.out.println("🛑 Stopping all workers...");
        for (Worker w : workerObjects) {
            w.stop();
        }
        for (Thread t : workerThreads) {
            t.interrupt();
        }
        System.out.println("✅ All workers stopped");
    }

    /**
     * Returns the number of currently alive worker threads.
     */
    public int activeWorkers() {
        int count = 0;
        for (Thread t : workerThreads) {
            if (t.isAlive()) count++;
        }
        return count;
    }
}
