Here is the updated `README.md` file content, merging both versions.

-----

````markdown
# QueueCTL

A **CLI-based background job queue system** built in **Java**, designed to manage background jobs, retries, exponential backoff, and a Dead Letter Queue (DLQ) for failed jobs.

---

## 🚀 Features

- 🧾 Enqueue background jobs through a CLI command
- ⚙️ Run one or more worker threads concurrently (`--count N`)
- 🔁 Retry failed jobs automatically with exponential backoff (`delay = base ^ attempts`)
- 💀 Dead Letter Queue (DLQ) for permanently failed jobs
- 💾 Persistent SQLite-based storage (jobs survive restarts)
- ⚡ Configurable retry and backoff parameters through config table
- 🧰 Cross-platform command execution (Windows CMD & Linux Bash support)

---

## 🧠 Architecture Overview

### 🔄 Job Lifecycle

| **State** | **Description** |
|:---|:---|
| `pending` | Waiting to be picked up by a worker |
| `processing` | Currently being executed |
| `completed` | Successfully executed |
| `failed` | Failed but will be retried |
| `dead` | Permanently failed, moved to DLQ |

---

## 🏃‍♂️ Quick Start & Setup

### 🧰 Prerequisites
- **Java 17+**
- **Maven 3.8+**

### 🏗️ Build

Clone the repository and build the executable `.jar` file:

```bash
git clone [https://github.com/your-username/queuectl.git](https://github.com/your-username/queuectl.git)
cd queuectl
mvn clean package
````

This creates `target/queuectl-1.0-SNAPSHOT.jar`.

### ▶️ Run

You can interact with the queue using the built `.jar`:

```bash
# General usage
java -jar target/queuectl-1.0-SNAPSHOT.jar <command>

# Example: Enqueue a new job
java -jar target/queuectl-1.0-SNAPSHOT.jar enqueue "{\"id\":\"job1\",\"command\":\"echo Hello QueueCTL\",\"max_retries\":3}"
```

-----

## 💻 CLI Commands

| **Command** | **Example** | **Description** |
|:---|:---|:---|
| **Enqueue** | `queuectl enqueue '{"id":"job1","command":"echo Hello"}'` | Add a new job |
| **Workers** | `queuectl worker start --count 2` | Start 2 workers concurrently |
| **List Jobs** | `queuectl jobs list` | List all jobs with states |
| **DLQ** | `queuectl dlq list` / `queuectl dlq retry job1` | Manage dead jobs |
| **Config** | `queuectl config set backoff_base 2` | Set config parameters |

-----

## 🧪 Example Run

Let's run a complete example. Open two separate terminal windows.

**In Terminal 1: Enqueue a job**

```bash
# Enqueue a simple echo job
java -jar target/queuectl-1.0-SNAPSHOT.jar enqueue "{\"id\":\"job3\",\"command\":\"echo QueueCTL Running\",\"max_retries\":3}"
```

**In Terminal 2: Start a worker**

```bash
# Start one worker process
java -jar target/queuectl-1.0-SNAPSHOT.jar worker start --count 1
```

**✅ Expected Output (in Terminal 2)**

The worker will pick up and execute the job:

```
Worker-1 claimed job=job3 command="echo QueueCTL Running"
[out] QueueCTL Running
✅ Worker-1 completed job job3
```

-----

## 💾 Database Schema (SQLite)

The application creates a `queue.db` file in the working directory.

### `jobs` table

| Column | Type | Description |
| :--- | :--- | :--- |
| `id` | `TEXT (PK)` | Unique job ID |
| `command` | `TEXT` | Command to execute |
| `state` | `TEXT` | `pending` / `completed` / `failed` / `dead` |
| `attempts` | `INTEGER` | Current retry attempts |
| `max_retries` | `INTEGER` | Max retries allowed |
| `created_at` | `TEXT` | Creation timestamp |
| `updated_at` | `TEXT` | Last update timestamp |

### `config` table

Stores runtime configurations (like backoff base, retry limits).

-----

## 🧰 Technologies Used

  * **Java 17**
  * **SQLite** (via `sqlite-jdbc`) for persistence
  * **Maven** for build automation
  * **Java `ProcessBuilder` API** for command execution

-----

## 🧾 Author

**Neel Suthar**

  * MTech, NIT Rourkela
  * 📧 `224cs3019@nitrkl.ac.in`
  * 💻 [GitHub Profile](https://www.google.com/search?q=https://github.com/neelsuthar) ---

## 🧪 Future Enhancements

  * [ ] Add CLI command for `jobs delete <id>`
  * [ ] Add `queuectl status` for a quick summary
  * [ ] Implement worker `stop` for graceful shutdown
  * [ ] Web dashboard for job monitoring

-----

## 🧭 License

MIT License © 2025 Neel Suthar

```
```
