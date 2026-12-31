// The sync relay of the author's app (gradle.properties, tawa.syncRelay): the one the released web app talks to, so that
// the subscriptions of installed users keep working. Its push part is at the same host, under /push/.
export const RELAY_URL = 'wss://tawa-sync.repassylaszlo.hu';
