package com.example.queuectl;

import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * JobStore is responsible for managing job persistence in SQLite.
 * It handles enqueueing, fetching, updating, and moving jobs across states.
 */
public class JobStore {
    private final Connection conn;

    public JobStore(Connection conn) throws SQLException {
        this.conn = conn;
        try (Statement s = conn.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL;"); // Better concurrency
            s.execute("CREATE TABLE IF NOT EXISTS jobs (" +
                    "id TEXT PRIMARY KEY, " +
                    "command TEXT, " +
                    "state TEXT, " +
                    "attempts INTEGER, " +
                    "max_retries INTEGER, " +
                    "created_at TEXT, " +
                    "updated_at TEXT)");
        }
    }

    /** Adds a new job to the queue */
    public void enqueue(Job job) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO jobs(id, command, state, attempts, max_retries, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)"
        )) {
            ps.setString(1, job.id);
            ps.setString(2, job.command);
            ps.setString(3, job.state);
            ps.setInt(4, job.attempts);
            ps.setInt(5, job.max_retries);
            ps.setString(6, job.created_at.toString());
            ps.setString(7, job.updated_at.toString());
            ps.executeUpdate();
        }
    }

    /** Retrieves a job by ID */
    public Job get(String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, command, state, attempts, max_retries, created_at, updated_at FROM jobs WHERE id = ?"
        )) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rowToJob(rs);
                return null;
            }
        }
    }

    /** Converts a DB row into a Job object */
    private Job rowToJob(ResultSet rs) throws SQLException {
        Job j = new Job();
        j.id = rs.getString(1);
        j.command = rs.getString(2);
        j.state = rs.getString(3);
        j.attempts = rs.getInt(4);
        j.max_retries = rs.getInt(5);
        j.created_at = Instant.parse(rs.getString(6));
        j.updated_at = Instant.parse(rs.getString(7));
        return j;
    }

    /** Returns all jobs with a specific state */
    public List<Job> listByState(String state) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, command, state, attempts, max_retries, created_at, updated_at FROM jobs WHERE state = ? ORDER BY created_at"
        )) {
            ps.setString(1, state);
            try (ResultSet rs = ps.executeQuery()) {
                List<Job> result = new ArrayList<>();
                while (rs.next()) result.add(rowToJob(rs));
                return result;
            }
        }
    }

    /** Atomically claims one pending job for processing */
    public Job claimPendingJob() throws SQLException {
        conn.setAutoCommit(false);
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id FROM jobs WHERE state = 'pending' ORDER BY created_at LIMIT 1"
        )) {
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    conn.commit();
                    return null;
                }
                String id = rs.getString(1);
                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE jobs SET state='processing', updated_at=? WHERE id=? AND state='pending'"
                )) {
                    String now = Instant.now().toString();
                    upd.setString(1, now);
                    upd.setString(2, id);
                    int affected = upd.executeUpdate();
                    conn.commit();
                    return (affected == 1) ? get(id) : null;
                }
            }
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    /** Marks a job as completed */
    public void markCompleted(String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE jobs SET state='completed', updated_at=? WHERE id=?"
        )) {
            ps.setString(1, Instant.now().toString());
            ps.setString(2, id);
            ps.executeUpdate();
        }
    }

    /** Moves a failed job back to pending or to DLQ if retries are exhausted */
    public void markFailedAndMaybeDLQ(Job job, boolean toDLQ) throws SQLException {
        if (toDLQ) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE jobs SET state='dead', updated_at=? WHERE id=?"
            )) {
                ps.setString(1, Instant.now().toString());
                ps.setString(2, job.id);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE jobs SET state='pending', attempts=?, updated_at=? WHERE id=?"
            )) {
                ps.setInt(1, job.attempts);
                ps.setString(2, Instant.now().toString());
                ps.setString(3, job.id);
                ps.executeUpdate();
            }
        }
    }

    /** Updates the attempt counter after a failed try */
    public void incrementAttempts(Job job) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE jobs SET attempts=?, updated_at=? WHERE id=?"
        )) {
            ps.setInt(1, job.attempts);
            ps.setString(2, Instant.now().toString());
            ps.setString(3, job.id);
            ps.executeUpdate();
        }
    }

    /** Lists all jobs (any state) */
    public List<Job> listAll() throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, command, state, attempts, max_retries, created_at, updated_at FROM jobs"
        )) {
            try (ResultSet rs = ps.executeQuery()) {
                List<Job> res = new ArrayList<>();
                while (rs.next()) res.add(rowToJob(rs));
                return res;
            }
        }
    }
}
