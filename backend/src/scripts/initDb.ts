import { initDatabase, pool } from "../db";
import { seedLeaguesAndClubs } from "../services/footballCatalog";
import { seedVerifiedPlayers } from "../services/playersCatalog";

initDatabase()
  .then(async () => {
    await seedLeaguesAndClubs();
    const inserted = await seedVerifiedPlayers();
    console.log(`Club League schema, economy config, clubs, and verified players (+${inserted}) initialized successfully.`);
    await pool.end();
    process.exit(0);
  })
  .catch((err) => {
    console.error("Failed to initialize database:", err);
    process.exit(1);
  });
