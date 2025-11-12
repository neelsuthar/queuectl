package com.example.queuectl;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.SQLException;
import java.util.List;

/**
 * CLI provides command-line access to all queuectl operations.
 * It connects user commands to JobStore, ConfigStore, and WorkerManager logic.
 */
public class CLI {
    private final JobStore store;
    private final ConfigStore config;
    private final WorkerManager manager;
    private final ObjectMapper mapper = new ObjectMapper();

    public CLI(JobStore store, ConfigStore config, WorkerManager manager) {
        this.store = store;
        this.config = config;
        this.manager = manager;
    }

    /** Entry point to interpret and execute CLI commands */
    public void run(String[] args) throws Exception {
        if (args.length == 0) {
            help();
            return;
        }

        String cmd = args[0];
        switch (cmd) {
            case "enqueue":
                handleEnqueue(args);
                break;

            case "worker":
                handleWorker(args);
                break;

            case "status":
                handleStatus();
                break;

            case "list":
                handleList(args);
                break;

            case "dlq":
                handleDLQ(args);
                break;

            case "config":
                handleConfig(args);
                break;

            case "help":
            default:
                help();
        }
    }

    /** Enqueue new job */
    private void handleEnqueue(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: enqueue '{\"id\":\"job1\",\"command\":\"echo hi\"}'");
            return;
        }
        Job job = mapper.readValue(args[1], Job.class);
        if (job.max_retries == 0)
            job.max_retries = Integer.parseInt(config.get("default_max_retries", "3"));

        store.enqueue(job);
        System.out.println("✅ Enqueued job: " + job.id);
    }

    /** Manage workers (start/stop) */
    private void handleWorker(String[] args) throws InterruptedException {
        if (args.length < 2) {
            System.err.println("Usage: worker <start|stop> [--count N]");
            return;
        }

        if (args[1].equals("start")) {
            int count = 1;
            for (int i = 2; i < args.length; i++) {
                if (args[i].equals("--count") && i + 1 < args.length)
                    count = Integer.parseInt(args[i + 1]);
            }
            manager.start(count);
            System.out.println("Started " + count + " worker(s).");
            try {
                Thread.sleep(Long.MAX_VALUE);
            } catch (InterruptedException e) {
                // Graceful stop when user interrupts
            }
        } else if (args[1].equals("stop")) {
            manager.stopAll();
        }
    }

    /** Print system status summary */
    private void handleStatus() throws SQLException {
        List<Job> all = store.listAll();
        long pending = all.stream().filter(j -> "pending".equals(j.state)).count();
        long processing = all.stream().filter(j -> "processing".equals(j.state)).count();
        long completed = all.stream().filter(j -> "completed".equals(j.state)).count();
        long dead = all.stream().filter(j -> "dead".equals(j.state)).count();

        System.out.println("📊 Queue Status:");
        System.out.println("Total Jobs: " + all.size());
        System.out.println("Pending: " + pending);
        System.out.println("Processing: " + processing);
        System.out.println("Completed: " + completed);
        System.out.println("Dead (DLQ): " + dead);
        System.out.println("Active Workers: " + manager.activeWorkers());
    }

    /** List jobs by state */
    private void handleList(String[] args) throws SQLException {
        String state = "pending";
        for (int i = 1; i < args.length; i++) {
            if (args[i].equals("--state") && i + 1 < args.length)
                state = args[i + 1];
        }

        List<Job> jobs = store.listByState(state);
        if (jobs.isEmpty()) {
            System.out.println("No jobs found in state: " + state);
            return;
        }

        System.out.println("🧾 Jobs (" + state + "):");
        for (Job j : jobs) {
            System.out.printf(" - %s | cmd='%s' | attempts=%d/%d%n",
                    j.id, j.command, j.attempts, j.max_retries);
        }
    }

    /** DLQ commands: list or retry */
    private void handleDLQ(String[] args) throws SQLException {
        if (args.length < 2) {
            System.err.println("Usage: dlq <list|retry jobId>");
            return;
        }

        if (args[1].equals("list")) {
            List<Job> deadJobs = store.listByState("dead");
            if (deadJobs.isEmpty()) {
                System.out.println("DLQ is empty.");
                return;
            }
            System.out.println("💀 Dead Letter Queue:");
            for (Job j : deadJobs) {
                System.out.printf(" - %s | cmd='%s' | attempts=%d%n", j.id, j.command, j.attempts);
            }

        } else if (args[1].equals("retry") && args.length >= 3) {
            String jobId = args[2];
            Job j = store.get(jobId);
            if (j == null) {
                System.err.println("No such job: " + jobId);
                return;
            }
            if (!"dead".equals(j.state)) {
                System.err.println("Job " + jobId + " is not in DLQ");
                return;
            }

            try (var conn = Utils.openDb()) {
                try (var ps = conn.prepareStatement(
                        "UPDATE jobs SET state='pending', attempts=0, updated_at=? WHERE id=?")) {
                    ps.setString(1, java.time.Instant.now().toString());
                    ps.setString(2, jobId);
                    ps.executeUpdate();
                }
            } catch (SQLException e) {
                System.err.println("Failed to retry job: " + e.getMessage());
            }

            System.out.println("🔁 Retried job: " + jobId);
        }
    }

    /** Configuration management */
    private void handleConfig(String[] args) throws SQLException {
        if (args.length < 2) {
            System.err.println("Usage: config set <key> <value>");
            return;
        }

        if (args[1].equals("set") && args.length >= 4) {
            config.set(args[2], args[3]);
            System.out.println("⚙️  Config updated: " + args[2] + " = " + args[3]);
        }
    }

    /** Print help text */
    private void help() {
        System.out.println("""
            queuectl - CLI commands:

              enqueue '{"id":"job1","command":"echo hi"}'
              worker start --count 3
              worker stop
              status
              list --state pending
              dlq list
              dlq retry job1
              config set backoff_base 2
              config set default_max_retries 3
            """);
    }
}
