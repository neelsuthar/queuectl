package com.example.queuectl;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.sql.SQLException;

/**
 * Worker continuously pulls pending jobs, executes them, and handles retries or failures.
 * Each worker runs on its own thread.
 */
public class Worker implements Runnable {
    private final JobStore store;
    private final ConfigStore config;
    private volatile boolean running = true;
    private final int workerId;

    public Worker(int workerId, JobStore store, ConfigStore config) {
        this.workerId = workerId;
        this.store = store;
        this.config = config;
    }

    /** Gracefully stop the worker */
    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        System.out.println("Worker-" + workerId + " started");

        while (running) {
            try {
                // Try to claim one pending job
                Job job = store.claimPendingJob();
                if (job == null) {
                    Thread.sleep(1000); // no job, wait before polling again
                    continue;
                }

                System.out.println("Worker-" + workerId + " claimed job=" + job.id + " command=\"" + job.command + "\"");
                boolean success = executeCommand(job.command);

                if (success) {
                    store.markCompleted(job.id);
                    System.out.println("✅ Worker-" + workerId + " completed job " + job.id);
                } else {
                    job.attempts += 1;
                    store.incrementAttempts(job);

                    int maxRetries = job.max_retries;
                    if (job.attempts > maxRetries) {
                        store.markFailedAndMaybeDLQ(job, true);
                        System.out.println("💀 Worker-" + workerId + " moved job=" + job.id + " to DLQ");
                    } else {
                        long base = Long.parseLong(config.get("backoff_base", "2"));
                        long delaySecs = (long) Math.pow(base, job.attempts);
                        System.out.println("⏳ Worker-" + workerId + " retrying job=" + job.id + " after " + delaySecs + "s (attempt " + job.attempts + ")");

                        // Schedule retry after backoff delay
                        new Thread(() -> {
                            try {
                                Thread.sleep(delaySecs * 1000);
                                store.markFailedAndMaybeDLQ(job, false);
                                System.out.println("🔁 Requeued job=" + job.id);
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }).start();
                    }
                }

            } catch (SQLException e) {
                System.err.println("DB error in Worker-" + workerId + ": " + e.getMessage());
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ignored) {}
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        System.out.println("🛑 Worker-" + workerId + " stopped");
    }

    /** Executes the given shell command and returns success/failure */
    private boolean executeCommand(String command) {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            String[] cmd;

            // Choose shell based on OS
            if (os.contains("win")) {
                cmd = new String[]{"cmd.exe", "/c", command};
            } else {
                cmd = new String[]{"/bin/bash", "-c", command};
            }

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true); // merge stderr with stdout

            Process p = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("[out] " + line);
                }
            }

            int exitCode = p.waitFor();
            if (exitCode != 0) {
                System.err.println("❌ Command failed with exit code " + exitCode);
            }
            return exitCode == 0;
        } catch (Exception e) {
            System.err.println("❌ Error executing command: " + e.getMessage());
            return false;
        }
    }


//    /** Executes the given shell command and returns success/failure */
//    private boolean executeCommand(String command) {
//        try {
//            ProcessBuilder pb = new ProcessBuilder("bash", "-c", command);
//            Process p = pb.start();
//
//            // Read stdout and stderr
//            try (BufferedReader out = new BufferedReader(new InputStreamReader(p.getInputStream()));
//                 BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
//                String line;
//                while ((line = out.readLine()) != null) System.out.println("[out] " + line);
//                while ((line = err.readLine()) != null) System.err.println("[err] " + line);
//            }
//
//            int exitCode = p.waitFor();
//            return exitCode == 0;
//        } catch (Exception e) {
//            System.err.println("❌ Error executing command: " + e.getMessage());
//            return false;
//        }
//    }
}
