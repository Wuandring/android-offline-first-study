import { describe, it, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from './server.js';

let server;
let baseUrl;

async function jsonFetch(path, options = {}) {
  const res = await fetch(`${baseUrl}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  const body = await res.json();
  return { status: res.status, body };
}

describe('Offline-First Mock Server', () => {
  beforeEach(async () => {
    server = createServer();
    await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
    const addr = server.address();
    baseUrl = `http://127.0.0.1:${addr.port}`;
  });

  afterEach(async () => {
    await new Promise((resolve) => server.close(resolve));
  });

  it('returns 5 seeded tasks on GET /api/tasks', async () => {
    const { status, body } = await jsonFetch('/api/tasks');
    assert.equal(status, 200);
    assert.equal(body.tasks.length, 5);
    assert.equal(body.tasks[0].version, 1);
  });

  it('supports idempotent POST /api/tasks with client UUID', async () => {
    const payload = {
      id: 'client-uuid-99',
      title: 'Tác vụ tạo khi offline',
      description: 'Đồng bộ idempotent',
      priority: 'HIGH',
      isCompleted: false,
    };

    const first = await jsonFetch('/api/tasks', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    assert.equal(first.status, 201);
    assert.equal(first.body.id, 'client-uuid-99');
    assert.equal(first.body.version, 1);

    const replay = await jsonFetch('/api/tasks', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    assert.equal(replay.status, 200);
    assert.equal(replay.body.id, 'client-uuid-99');

    const list = await jsonFetch('/api/tasks');
    assert.equal(list.body.tasks.filter((t) => t.id === 'client-uuid-99').length, 1);
  });

  it('enforces optimistic locking (409 Conflict) and allows force overwrite', async () => {
    // Simulate remote edit on server -> bumps task-seed-02 to v2
    const remoteEdit = await jsonFetch('/api/admin/server-edit/task-seed-02', {
      method: 'POST',
      body: JSON.stringify({}),
    });
    assert.equal(remoteEdit.status, 200);
    assert.equal(remoteEdit.body.version, 2);

    // Client attempts stale PUT with baseVersion = 1 -> expects 409 Conflict
    const conflict = await jsonFetch('/api/tasks/task-seed-02', {
      method: 'PUT',
      body: JSON.stringify({
        title: 'Local Offline Edit',
        description: 'Edited while offline',
        priority: 'HIGH',
        isCompleted: false,
        baseVersion: 1,
        force: false,
      }),
    });
    assert.equal(conflict.status, 409);
    assert.equal(conflict.body.error, 'VERSION_CONFLICT');
    assert.equal(conflict.body.serverTask.version, 2);

    // Client resolves conflict with force=true -> succeeds and bumps to v3
    const resolved = await jsonFetch('/api/tasks/task-seed-02', {
      method: 'PUT',
      body: JSON.stringify({
        title: 'Merged Edit',
        description: 'Resolved conflict',
        priority: 'HIGH',
        isCompleted: true,
        baseVersion: 2,
        force: true,
      }),
    });
    assert.equal(resolved.status, 200);
    assert.equal(resolved.body.version, 3);
    assert.equal(resolved.body.title, 'Merged Edit');
  });

  it('supports idempotent soft-delete tombstone and admin reset', async () => {
    const del1 = await jsonFetch('/api/tasks/task-seed-05', { method: 'DELETE' });
    assert.equal(del1.status, 200);
    assert.equal(del1.body.deleted, true);

    const del2 = await jsonFetch('/api/tasks/task-seed-05', { method: 'DELETE' });
    assert.equal(del2.status, 200);

    const reset = await jsonFetch('/api/admin/reset', { method: 'POST' });
    assert.equal(reset.status, 200);
    assert.equal(reset.body.tasks.filter((t) => !t.isDeleted).length, 5);
  });

  it('applies HTTP_500 fault injection only on /api/tasks*', async () => {
    await jsonFetch('/api/admin/config', {
      method: 'POST',
      body: JSON.stringify({ latencyMs: 0, failureMode: 'HTTP_500' }),
    });

    const failed = await jsonFetch('/api/tasks');
    assert.equal(failed.status, 500);
    assert.equal(failed.body.error, 'INJECTED_SERVER_ERROR');

    // Admin endpoint still works cleanly
    const adminState = await jsonFetch('/api/admin/state');
    assert.equal(adminState.status, 200);
  });
});
