package com.example.queuectl;

import java.time.Instant;
public class Job {
    public String id;
    public String command;
    public String state; // pending, processing, completed, failed, dead
    public int attempts;
    public int max_retries;
    public Instant created_at;
    public Instant updated_at;

    public Job() {
        this.state = "pending";
        this.attempts = 0;
        this.max_retries = 3;
        this.created_at = Instant.now();
        this.updated_at = this.created_at;
    }


    public Job(String id, String command, int maxRetries) {
        this.id = id;
        this.command = command;
        this.state = "pending";
        this.attempts = 0;
        this.max_retries = maxRetries;
        this.created_at = Instant.now();
        this.updated_at = this.created_at;
    }
}
