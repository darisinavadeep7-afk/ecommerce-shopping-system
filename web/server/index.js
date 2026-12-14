import { createApp } from './app.js';
import { openDatabase } from './db.js';

const PORT = Number(process.env.PORT || 3001);
const db = openDatabase();
const app = createApp({ db });

const server = app.listen(PORT, () => {
  console.log(`ShopSphere web server listening at http://localhost:${PORT}`);
});

function shutdown() {
  server.close(() => {
    try {
      db.close();
    } catch {
      // ignore
    }
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
