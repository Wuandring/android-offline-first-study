import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const slidesDir = path.resolve(__dirname, '..');
const androidAppDir = path.resolve(slidesDir, '..', 'android-app');
const snippetsDir = path.join(slidesDir, 'snippets');

const SOURCE_FILES = [
  'app/src/main/java/com/nhom4/offlinefirst/ui/TaskListUiState.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/local/entity/TaskEntity.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/local/entity/OutboxOperationEntity.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/local/dao/TaskDao.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/repository/OfflineFirstTaskRepository.kt',
  'app/src/main/java/com/nhom4/offlinefirst/core/network/NetworkMonitor.kt',
  'app/src/main/java/com/nhom4/offlinefirst/core/util/RetryPolicy.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/sync/SyncEngine.kt',
  'app/src/main/java/com/nhom4/offlinefirst/ui/TaskListViewModel.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/sync/SyncWorker.kt',
  'app/src/main/java/com/nhom4/offlinefirst/data/sync/SyncScheduler.kt',
  'app/src/test/java/com/nhom4/offlinefirst/ui/TaskListViewModelTest.kt',
];

fs.mkdirSync(snippetsDir, { recursive: true });

for (const relPath of SOURCE_FILES) {
  const srcPath = path.join(androidAppDir, relPath);
  if (!fs.existsSync(srcPath)) {
    console.error(`[sync-snippets] ERROR: Missing source file: ${srcPath}`);
    process.exit(1);
  }
  const destPath = path.join(snippetsDir, path.basename(relPath));
  fs.copyFileSync(srcPath, destPath);
}

console.log(`[sync-snippets] Synced ${SOURCE_FILES.length} Kotlin snippet files into slides/snippets/`);
