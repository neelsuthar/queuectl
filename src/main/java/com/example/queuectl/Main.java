package com.example.queuectl;

import java.sql.Connection;

/**
 * Main entry point for the queuectl CLI application.
 * Initializes the database, configuration, and CLI interface.
 */
public class Main {
    public static void main(String[] args) {
        try (Connection conn = Utils.openDb()) {
            // Initialize core components
            JobStore store = new JobStore(conn);
            ConfigStore config = new ConfigStore(conn);

            // Ensure default config values exist
            config.set("backoff_base", config.get("backoff_base", "2"));
            config.set("default_max_retries", config.get("default_max_retries", "3"));

            WorkerManager manager = new WorkerManager(store, config);
            CLI cli = new CLI(store, config, manager);

            // Execute user command
            cli.run(args);

        } catch (Exception e) {
            System.err.println("❌ Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
