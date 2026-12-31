// The rules of the daily backup into a folder, without the browser: the name of each day's file and which to remove.

/** How many days of backups stay in the folder. */
export const KEPT_FILES = 30;

const DAILY_NAME = /^tawa-daily-\d{4}-\d{2}-\d{2}\.json$/;

/** One file a day, by the local date; a later save of the same day replaces it. */
export const dailyFileName = (now: Date): string => {
  const two = (value: number) => String(value).padStart(2, '0');
  return `tawa-daily-${now.getFullYear()}-${two(now.getMonth() + 1)}-${two(now.getDate())}.json`;
};

/** The oldest daily files over the limit. Any other file of the folder is left alone. */
export const filesToRemove = (names: readonly string[], keep = KEPT_FILES): string[] => {
  const daily = names.filter((name) => DAILY_NAME.test(name)).sort();
  return daily.slice(0, Math.max(0, daily.length - keep));
};
