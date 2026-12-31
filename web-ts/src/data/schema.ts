// The tables of the database, as the Kotlin app's Room (version 5) makes and migrates them. The same file as the
// Kotlin app's: its statements are those of `schemas/.../5.json` and of the migrations in `AppDatabase.kt`.
import type { Db } from './db';

export const SCHEMA_VERSION = 5;
export const IDENTITY_HASH = '8fdbad46cc03e22074f811cd45806568';

/** Room's bookkeeping: the identity hash of the schema the file has. */
const ROOM_MASTER = [
  'CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)',
  `INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '${IDENTITY_HASH}')`,
];

/** Version 5 from scratch, as `5.json` has it. */
const CREATE_V5: string[] = [
  'CREATE TABLE IF NOT EXISTS `practices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorArgb` INTEGER NOT NULL, `notes` TEXT, `archived` INTEGER NOT NULL, `archivedAt` TEXT, `createdAt` TEXT NOT NULL, `timerMinutes` INTEGER NOT NULL, `practiceType` TEXT NOT NULL, `dailyGoal` INTEGER NOT NULL, `malaOffset` INTEGER NOT NULL, `mantraOrder` INTEGER, `looseMantras` INTEGER NOT NULL DEFAULT 0, `mantraGoal` INTEGER, `weeklyGoal` INTEGER)',
  'CREATE TABLE IF NOT EXISTS `reminder_slots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `practiceId` INTEGER NOT NULL, `minuteOfDay` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, `timerMinutes` INTEGER, FOREIGN KEY(`practiceId`) REFERENCES `practices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )',
  'CREATE UNIQUE INDEX IF NOT EXISTS `index_reminder_slots_practiceId_minuteOfDay` ON `reminder_slots` (`practiceId`, `minuteOfDay`)',
  'CREATE TABLE IF NOT EXISTS `entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `practiceId` INTEGER NOT NULL, `date` TEXT NOT NULL, `slotId` INTEGER NOT NULL, `status` TEXT NOT NULL, `value` INTEGER, `answeredAt` TEXT NOT NULL, `source` TEXT NOT NULL, `minutes` INTEGER, `minuteOfDay` INTEGER, `note` TEXT, FOREIGN KEY(`practiceId`) REFERENCES `practices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )',
  'CREATE UNIQUE INDEX IF NOT EXISTS `index_entries_practiceId_date_slotId` ON `entries` (`practiceId`, `date`, `slotId`)',
  'CREATE INDEX IF NOT EXISTS `idx_entries_practice_date` ON `entries` (`practiceId`, `date`)',
  'CREATE TABLE IF NOT EXISTS `reminder_occurrences` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `practiceId` INTEGER NOT NULL, `slotId` INTEGER NOT NULL, `scheduledDate` TEXT NOT NULL, `scheduledAtEpochMs` INTEGER NOT NULL, `state` TEXT NOT NULL, `exact` INTEGER NOT NULL, `notifiedAtEpochMs` INTEGER, `resolveDeadlineMs` INTEGER NOT NULL, FOREIGN KEY(`practiceId`) REFERENCES `practices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )',
  'CREATE UNIQUE INDEX IF NOT EXISTS `index_reminder_occurrences_practiceId_slotId_scheduledDate` ON `reminder_occurrences` (`practiceId`, `slotId`, `scheduledDate`)',
  'CREATE INDEX IF NOT EXISTS `idx_occ_state` ON `reminder_occurrences` (`state`)',
  'CREATE INDEX IF NOT EXISTS `idx_occ_deadline` ON `reminder_occurrences` (`resolveDeadlineMs`)',
  'CREATE TABLE IF NOT EXISTS `sync_items` (`kind` TEXT NOT NULL, `practice` TEXT NOT NULL, `uid` TEXT NOT NULL, `atEpochMs` INTEGER NOT NULL, `content` TEXT, `aliasOf` TEXT, `localId` INTEGER, PRIMARY KEY(`kind`, `practice`, `uid`))',
  ...ROOM_MASTER,
];

/** The Kotlin migrations, in order: each runs on every database older than its `from`. */
const MIGRATIONS: { from: number; statements: string[] }[] = [
  {
    from: 1,
    statements: [
      'ALTER TABLE practices ADD COLUMN mantraOrder INTEGER',
      'ALTER TABLE practices ADD COLUMN looseMantras INTEGER NOT NULL DEFAULT 0',
      'ALTER TABLE reminder_slots ADD COLUMN timerMinutes INTEGER',
    ],
  },
  {
    from: 2,
    statements: [
      'CREATE TABLE IF NOT EXISTS `sync_items` (`kind` TEXT NOT NULL, `practice` TEXT NOT NULL, `uid` TEXT NOT NULL, `atEpochMs` INTEGER NOT NULL, `content` TEXT, `aliasOf` TEXT, `localId` INTEGER, PRIMARY KEY(`kind`, `practice`, `uid`))',
      'ALTER TABLE entries ADD COLUMN note TEXT',
      "UPDATE entries SET value = (SELECT SUM(other.value) FROM entries AS other WHERE other.practiceId = entries.practiceId AND other.date = entries.date AND other.slotId < 0 AND other.value IS NOT NULL) WHERE slotId < 0 AND value IS NOT NULL AND slotId = (SELECT MAX(other.slotId) FROM entries AS other WHERE other.practiceId = entries.practiceId AND other.date = entries.date AND other.slotId < 0 AND other.value IS NOT NULL)",
      'DELETE FROM entries WHERE slotId < 0 AND value IS NOT NULL AND EXISTS (SELECT 1 FROM entries AS other WHERE other.practiceId = entries.practiceId AND other.date = entries.date AND other.slotId < 0 AND other.value IS NOT NULL AND other.slotId > entries.slotId)',
      "UPDATE entries SET answeredAt = date || 'T00:00:00Z', minuteOfDay = NULL WHERE value IS NOT NULL",
    ],
  },
  { from: 3, statements: ['ALTER TABLE practices ADD COLUMN mantraGoal INTEGER'] },
  { from: 4, statements: ['ALTER TABLE practices ADD COLUMN weeklyGoal INTEGER'] },
];

/**
 * Makes the file what the Kotlin app expects: version 5 from nothing, the migrations from an older version, all in one
 * transaction. Refuses a file of a newer version, which the app would not understand either.
 */
export const openSchema = async (db: Db): Promise<void> => {
  // The pragma is per connection and does nothing inside a transaction, so it comes first.
  await db.exec('PRAGMA foreign_keys = ON');
  await db.transaction(async (exec) => {
    const [row] = await exec('PRAGMA user_version');
    const version = Number(row?.user_version ?? 0);
    if (version > SCHEMA_VERSION) {
      throw new Error(`The database is of version ${version}, newer than ${SCHEMA_VERSION}; this app cannot open it.`);
    }
    if (version === 0) {
      for (const statement of CREATE_V5) await exec(statement);
    } else if (version < SCHEMA_VERSION) {
      for (const migration of MIGRATIONS) {
        if (migration.from < version) continue;
        for (const statement of migration.statements) await exec(statement);
      }
      for (const statement of ROOM_MASTER) await exec(statement);
    }
    if (version !== SCHEMA_VERSION) await exec(`PRAGMA user_version = ${SCHEMA_VERSION}`);
  });
};
