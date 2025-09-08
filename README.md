# Project Differ

Scalable tool to compare two project folders for structure and code differences.

- Frontend: React + TypeScript + Vite. Drag-and-drop two folders, zip in-browser, upload, and render diffs.
- Backend: Java 17 + Spring Boot. Accepts zipped folders, unzips, walks trees, hashes files, and produces structure and unified text diffs.

## Quick start

Prereqs: Node 18+, Java 17+, Maven 3.9+

### Backend

```bash
cd server
mvn spring-boot:run
```

Server listens on `http://localhost:8080`.

### Frontend

```bash
cd frontend
npm install
npm run dev
```

App runs on `http://localhost:5173`. Requests to `/api` proxy to the backend.

## Usage

1. Open the app.
2. Drag-and-drop two project folders (or click inside each zone to select a folder).
3. Click Compare. The app zips both folders client-side and uploads to the backend.
4. View structure and per-file diffs.

## System design and scalability

- Upload model: Client performs in-browser zipping to reduce upload size. Backend accepts `multipart/form-data` with `left.zip` and `right.zip`.
- Processing pipeline:
  - Write uploads to temp storage and unzip.
  - Walk both trees, build maps of `path -> {type, hash}`.
  - Compute set union of paths to derive adds/removes/unchanged.
  - For modified files (hash differs), generate a unified, line-based diff.
- Complexity: O(N) to hash files + O(D) to produce diffs, where N is number of files and D is total lines in modified files. Memory bounded by streaming unzip and per-file hashing.
- Horizontal scale:
  - Backend is stateless; deploy behind a load balancer with sticky sessions optional.
  - Offload large compares to a job queue (e.g., RabbitMQ) and persist results in a store; notify client via polling or websockets.
  - Store large uploads in object storage (S3/Azure Blob/MinIO) instead of local disk. Stream unzip/scan to reduce disk usage.
- Optional MySQL:
  - Persist compare jobs (job_id, status, metadata, metrics) and result manifests for later retrieval/shareable links.
  - Schema sketch: jobs(id PK, created_at, status, left_size, right_size, duration_ms); diff_items(job_id FK, path, kind, status, diff_locator).
- Security:
  - Enforce max upload size and file count; deny executables by extension if desired.
  - Sanitize zip entries to prevent ZipSlip; current implementation relies on commons-compress entry names, but keep checks in place.
  - Add authentication if exposing beyond local use.

## Notes and trade-offs

- Diffing uses a simple line-based algorithm for portability. For higher fidelity, integrate JGit diff or Google diff-match-patch.
- Binary files are compared by hash only; no diff body is produced.
- Ignore rules can be added (e.g., .gitignore-style) to skip build artifacts and dependencies.

## Project layout

- frontend/ React UI (drag-and-drop, zipping, results rendering)
- server/ Spring Boot API (/api/compare)

## Future enhancements

- Job queue + persistence (MySQL) for very large compares.
- Streaming result feed and progress updates.
- Side-by-side rich diff UI (Monaco) with syntax highlighting and virtualized lists.
