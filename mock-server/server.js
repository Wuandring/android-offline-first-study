import http from 'node:http';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const SEED_TASKS = [
  {
    id: 'task-seed-01',
    title: 'Thiết kế kiến trúc Clean Architecture + SSOT',
    description: 'Chốt sơ đồ UI -> Domain -> Data, dùng Room làm Single Source of Truth.',
    priority: 'HIGH',
    isCompleted: true,
    version: 1,
    updatedAt: 1765900000000,
    isDeleted: false,
  },
  {
    id: 'task-seed-02',
    title: 'Cài đặt Outbox Pattern & Optimistic UI',
    description: 'Ghi Room + OutboxOperation trong @Transaction để UI phản hồi tức thì khi mất mạng.',
    priority: 'HIGH',
    isCompleted: false,
    version: 1,
    updatedAt: 1765900600000,
    isDeleted: false,
  },
  {
    id: 'task-seed-03',
    title: 'Xử lý Conflict HTTP 409 với Optimistic Locking',
    description: 'So sánh baseVersion và server version; hỗ trợ Keep Local, Keep Server và Merge.',
    priority: 'HIGH',
    isCompleted: false,
    version: 1,
    updatedAt: 1765901200000,
    isDeleted: false,
  },
  {
    id: 'task-seed-04',
    title: 'Tối ưu Flow pipeline với debounce & WhileSubscribed(5000)',
    description: 'Kết hợp NetworkMonitor callbackFlow, search query và filter trong ViewModel.',
    priority: 'MEDIUM',
    isCompleted: false,
    version: 1,
    updatedAt: 1765901800000,
    isDeleted: false,
  },
  {
    id: 'task-seed-05',
    title: 'Kiểm thử SyncWorker & Turbine Unit Test',
    description: 'Viết unit test với StandardTestDispatcher, Room in-memory và TestListenableWorkerBuilder.',
    priority: 'LOW',
    isCompleted: false,
    version: 1,
    updatedAt: 1765902400000,
    isDeleted: false,
  },
];

const VALID_PRIORITIES = new Set(['LOW', 'MEDIUM', 'HIGH']);
const VALID_FAILURE_MODES = new Set(['NONE', 'HTTP_500', 'FLAKY_50']);

function cloneSeeds() {
  return SEED_TASKS.map((t) => ({ ...t }));
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', (chunk) => chunks.push(chunk));
    req.on('end', () => {
      if (chunks.length === 0) {
        resolve({});
        return;
      }
      try {
        const raw = Buffer.concat(chunks).toString('utf8');
        resolve(raw.trim() ? JSON.parse(raw) : {});
      } catch (err) {
        reject(new Error('INVALID_JSON'));
      }
    });
    req.on('error', reject);
  });
}

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET, POST, PUT, DELETE, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type',
  });
  res.end(body);
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function getLanUrls(port) {
  const urls = [];
  const nets = os.networkInterfaces();
  for (const entries of Object.values(nets)) {
    for (const net of entries || []) {
      if (net.family === 'IPv4' && !net.internal) {
        urls.push(`http://${net.address}:${port}/`);
      }
    }
  }
  return [...new Set(urls)];
}

export function createServer() {
  let tasks = cloneSeeds();
  let config = {
    latencyMs: 0,
    failureMode: 'NONE', // NONE | HTTP_500 | FLAKY_50
  };
  let logs = [];

  function appendLog(method, reqPath, statusCode, note = '') {
    logs.unshift({
      id: `${Date.now()}-${Math.random().toString(16).slice(2, 8)}`,
      timestamp: new Date().toISOString(),
      method,
      path: reqPath,
      statusCode,
      note,
    });
    if (logs.length > 50) {
      logs = logs.slice(0, 50);
    }
  }

  const server = http.createServer(async (req, res) => {
    if (req.method === 'OPTIONS') {
      res.writeHead(204, {
        'Access-Control-Allow-Origin': '*',
        'Access-Control-Allow-Methods': 'GET, POST, PUT, DELETE, OPTIONS',
        'Access-Control-Allow-Headers': 'Content-Type',
      });
      res.end();
      return;
    }

    const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
    const pathname = url.pathname;
    const method = req.method || 'GET';

    // Serve Web Control Panel
    if (method === 'GET' && pathname === '/') {
      const htmlPath = path.join(__dirname, 'public', 'index.html');
      try {
        const html = fs.readFileSync(htmlPath, 'utf8');
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        res.end(html);
      } catch {
        sendJson(res, 500, { error: 'DASHBOARD_NOT_FOUND' });
      }
      return;
    }

    if (method === 'GET' && pathname === '/api/health') {
      sendJson(res, 200, { status: 'ok', serverTime: Date.now() });
      return;
    }

    // Admin routes (never subject to fault injection)
    if (pathname === '/api/admin/state' && method === 'GET') {
      const addr = server.address();
      const port = typeof addr === 'object' && addr ? addr.port : Number(process.env.PORT || 3000);
      sendJson(res, 200, { tasks, config, logs, lanUrls: getLanUrls(port) });
      return;
    }

    if (pathname === '/api/admin/config' && method === 'POST') {
      try {
        const body = await readJsonBody(req);
        if (typeof body.latencyMs === 'number' && body.latencyMs >= 0 && body.latencyMs <= 10000) {
          config.latencyMs = Math.round(body.latencyMs);
        }
        if (typeof body.failureMode === 'string' && VALID_FAILURE_MODES.has(body.failureMode)) {
          config.failureMode = body.failureMode;
        }
        appendLog(method, pathname, 200, `Config updated: ${config.failureMode}, ${config.latencyMs}ms`);
        sendJson(res, 200, { config });
      } catch {
        sendJson(res, 400, { error: 'INVALID_JSON' });
      }
      return;
    }

    if (pathname.startsWith('/api/admin/server-edit/') && method === 'POST') {
      const id = decodeURIComponent(pathname.replace('/api/admin/server-edit/', ''));
      const task = tasks.find((t) => t.id === id && !t.isDeleted);
      if (!task) {
        sendJson(res, 404, { error: 'TASK_NOT_FOUND' });
        return;
      }
      let body = {};
      try {
        body = await readJsonBody(req);
      } catch {
        sendJson(res, 400, { error: 'INVALID_JSON' });
        return;
      }
      const nextVersion = task.version + 1;
      const baseTitle = task.title.replace(/\s*\[Server v\d+\]$/, '');
      task.title = typeof body.title === 'string' && body.title.trim()
        ? body.title.trim()
        : `${baseTitle} [Server v${nextVersion}]`;
      if (typeof body.description === 'string') {
        task.description = body.description;
      } else {
        task.description = `${task.description.replace(/\s*\(Cập nhật trên server v\d+\)$/, '')} (Cập nhật trên server v${nextVersion})`;
      }
      task.version = nextVersion;
      task.updatedAt = Date.now();
      appendLog(method, pathname, 200, `Remote edit simulated -> v${task.version}`);
      sendJson(res, 200, task);
      return;
    }

    if (pathname === '/api/admin/reset' && method === 'POST') {
      tasks = cloneSeeds();
      config = { latencyMs: 0, failureMode: 'NONE' };
      logs = [];
      appendLog(method, pathname, 200, 'Reset seed data');
      sendJson(res, 200, { tasks, config, logs });
      return;
    }

    // Apply fault injection ONLY to /api/tasks*
    if (pathname.startsWith('/api/tasks')) {
      if (config.latencyMs > 0) {
        await sleep(config.latencyMs);
      }
      if (config.failureMode === 'HTTP_500') {
        appendLog(method, pathname, 500, 'Injected HTTP 500');
        sendJson(res, 500, { error: 'INJECTED_SERVER_ERROR', message: 'Simulated 500 error from mock server' });
        return;
      }
      if (config.failureMode === 'FLAKY_50' && Math.random() < 0.5) {
        appendLog(method, pathname, 503, 'Injected Flaky 503');
        sendJson(res, 503, { error: 'INJECTED_FLAKY_ERROR', message: 'Simulated transient 503 error' });
        return;
      }

      // GET /api/tasks
      if (pathname === '/api/tasks' && method === 'GET') {
        appendLog(method, pathname, 200, `Returned ${tasks.length} tasks`);
        sendJson(res, 200, { tasks, serverTime: Date.now() });
        return;
      }

      // POST /api/tasks (Idempotent create using client-supplied UUID)
      if (pathname === '/api/tasks' && method === 'POST') {
        let body;
        try {
          body = await readJsonBody(req);
        } catch {
          sendJson(res, 400, { error: 'INVALID_JSON' });
          return;
        }
        const id = typeof body.id === 'string' && body.id.trim()
          ? body.id.trim()
          : `task-${Date.now()}-${Math.random().toString(16).slice(2, 6)}`;
        const existing = tasks.find((t) => t.id === id);
        if (existing) {
          appendLog(method, pathname, 200, `Idempotent replay for ${id}`);
          sendJson(res, 200, existing);
          return;
        }
        const title = typeof body.title === 'string' ? body.title.trim() : '';
        if (!title) {
          sendJson(res, 400, { error: 'TITLE_REQUIRED' });
          return;
        }
        const priority = VALID_PRIORITIES.has(body.priority) ? body.priority : 'MEDIUM';
        const created = {
          id,
          title,
          description: typeof body.description === 'string' ? body.description : '',
          priority,
          isCompleted: Boolean(body.isCompleted),
          version: 1,
          updatedAt: typeof body.updatedAt === 'number' ? body.updatedAt : Date.now(),
          isDeleted: false,
        };
        tasks.unshift(created);
        appendLog(method, pathname, 201, `Created ${id} (v1)`);
        sendJson(res, 201, created);
        return;
      }

      // PUT /api/tasks/:id (Optimistic Locking)
      if (pathname.startsWith('/api/tasks/') && method === 'PUT') {
        const id = decodeURIComponent(pathname.replace('/api/tasks/', ''));
        const task = tasks.find((t) => t.id === id);
        if (!task) {
          appendLog(method, pathname, 404, `Task ${id} not found`);
          sendJson(res, 404, { error: 'TASK_NOT_FOUND' });
          return;
        }
        let body;
        try {
          body = await readJsonBody(req);
        } catch {
          sendJson(res, 400, { error: 'INVALID_JSON' });
          return;
        }
        const force = Boolean(body.force);
        const baseVersion = typeof body.baseVersion === 'number' ? body.baseVersion : null;

        if (!force && baseVersion !== task.version) {
          appendLog(method, pathname, 409, `Conflict ${id}: client base v${baseVersion} != server v${task.version}`);
          sendJson(res, 409, {
            error: 'VERSION_CONFLICT',
            message: `Phiên bản xung đột: client dựa trên v${baseVersion}, server đang ở v${task.version}`,
            serverTask: task,
          });
          return;
        }

        if (typeof body.title === 'string' && body.title.trim()) {
          task.title = body.title.trim();
        }
        if (typeof body.description === 'string') {
          task.description = body.description;
        }
        if (VALID_PRIORITIES.has(body.priority)) {
          task.priority = body.priority;
        }
        if (typeof body.isCompleted === 'boolean') {
          task.isCompleted = body.isCompleted;
        }
        task.isDeleted = false;
        task.version += 1;
        task.updatedAt = Date.now();
        appendLog(method, pathname, 200, `Updated ${id} -> v${task.version}${force ? ' (forced)' : ''}`);
        sendJson(res, 200, task);
        return;
      }

      // DELETE /api/tasks/:id (Idempotent soft-delete tombstone)
      if (pathname.startsWith('/api/tasks/') && method === 'DELETE') {
        const id = decodeURIComponent(pathname.replace('/api/tasks/', ''));
        const task = tasks.find((t) => t.id === id);
        if (!task) {
          appendLog(method, pathname, 200, `Idempotent delete (already absent): ${id}`);
          sendJson(res, 200, { deleted: true, id });
          return;
        }
        if (!task.isDeleted) {
          task.isDeleted = true;
          task.version += 1;
          task.updatedAt = Date.now();
        }
        appendLog(method, pathname, 200, `Soft-deleted ${id} (v${task.version})`);
        sendJson(res, 200, { deleted: true, id, version: task.version });
        return;
      }
    }

    sendJson(res, 404, { error: 'NOT_FOUND' });
  });

  return server;
}

const isDirectRun =
  process.argv[1] && pathToFileURL(path.resolve(process.argv[1])).href === import.meta.url;

if (isDirectRun) {
  const port = Number(process.env.PORT || 3000);
  const host = process.env.HOST || '0.0.0.0';
  const server = createServer();
  server.listen(port, host, () => {
    console.log(`Offline-First Mock Server running at http://localhost:${port}`);
    console.log(`Android Emulator URL: http://10.0.2.2:${port}/`);
    console.log(`USB (adb reverse tcp:${port} tcp:${port}): http://127.0.0.1:${port}/`);
    const lanUrls = getLanUrls(port);
    if (lanUrls.length > 0) {
      console.log(`Physical Phone (Wi-Fi LAN): ${lanUrls.join(' | ')}`);
    }
  });
}
