// Browser test for the one-canvas trial page (web-proba).
// Usage: node test.mjs [chrome|firefox]...   (default: both)
// Every browser runs twice at the same time, with separate profiles: "text" (typing and storage) and "rest".
import { spawn } from 'node:child_process';
import { mkdtemp, mkdir, rm } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SERVE = path.resolve(HERE, '..', 'serve.py');
const PORT = 8765;
const ORIGIN = `http://localhost:${PORT}`;
const VIEWPORT = { width: 420, height: 800 };
const EXECUTABLE = {
  chrome: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  firefox: 'C:/Program Files/Mozilla Firefox/firefox.exe',
};
const TEXT = 'árvíztűrő tükörfúrógép ÁRVÍZTŰRŐ TÜKÖRFÚRÓGÉP';
const SAVED = 'Ő' + TEXT; // the text after step 3
const SAVES = 20;
// Between two keys, in ms: a fast typist. Compose moves the cursor only in the next frame, so keys that
// come with no pause at all after an arrow or Home get to the wrong place.
const PAUSE = 50;

// Runs fn(arg) in the page every 100 ms until it returns a truthy value.
// On timeout, throws with the description and the current state.
async function waitFor(page, description, fn, arg, timeout = 15000) {
  const deadline = Date.now() + timeout;
  for (;;) {
    const value = await page.evaluate(fn, arg).catch(() => null);
    if (value) return value;
    if (Date.now() > deadline) break;
    await new Promise((resolve) => setTimeout(resolve, 100));
  }
  const state = await page
    .evaluate(() => JSON.stringify(window.proba?.state ?? null))
    .catch((e) => `<unreadable: ${e.message}>`);
  throw new Error(`timeout waiting for ${description}; state: ${state}`);
}

const pause = () => new Promise((resolve) => setTimeout(resolve, PAUSE));

// Types as a keyboard does, with key events. In Chrome Puppeteer would insert the letters that are not on a US
// keyboard without them, as if they were pasted.
async function type(page, name, text) {
  const session = name === 'chrome' ? await page.createCDPSession() : null;
  for (const key of text) {
    if (session && key > '~') {
      const event = { key, text: key, unmodifiedText: key, windowsVirtualKeyCode: 220, code: 'Backslash' };
      await session.send('Input.dispatchKeyEvent', { type: 'keyDown', ...event });
      await session.send('Input.dispatchKeyEvent', { ...event, type: 'keyUp', text: undefined });
    } else {
      await page.keyboard.type(key);
    }
    await pause();
  }
  await session?.detach();
}

// Button centre (CSS px), read fresh from the page state.
async function position(page, key) {
  return waitFor(page, `position ${key}`, (k) => window.proba?.state?.[k] ?? null, key);
}

async function clickAt(page, key) {
  const [x, y] = await position(page, key);
  await page.mouse.click(x, y);
}

// Page-side predicates (must be self-contained, they are serialised).
function textIs(expected) {
  return window.proba?.state?.text === expected;
}

function notesAndText(a) {
  const s = window.proba?.state;
  return !!s && JSON.stringify(s.notes) === JSON.stringify(a.notes) && (a.text === undefined || s.text === a.text);
}

async function waitForServer(exited) {
  const deadline = Date.now() + 15000;
  for (;;) {
    if (exited() !== null) throw new Error(`serve.py exited with ${exited()}`);
    try {
      await (await fetch(ORIGIN)).arrayBuffer();
      return;
    } catch {
      // not up yet
    }
    if (Date.now() > deadline) throw new Error(`no answer from ${ORIGIN}`);
    await new Promise((resolve) => setTimeout(resolve, 100));
  }
}

// Runs all checks for one browser. Returns the number of failed checks.
async function runBrowser(name, part, shotsDir) {
  const userDataDir = await mkdtemp(path.join(os.tmpdir(), `proba-${name}-`));
  const errors = [];
  let browser = null;
  let failures = 0;

  const check = async (label, fn) => {
    try {
      await fn();
      console.log(`${name} ok: ${label}`);
    } catch (e) {
      console.log(`${name} FAILED: ${label} – ${e.message}`);
      failures++;
    }
  };

  // Launches the browser on the shared profile and opens the page.
  const open = async () => {
    const options = {
      browser: name,
      executablePath: EXECUTABLE[name],
      userDataDir,
      headless: true,
      defaultViewport: VIEWPORT,
    };
    if (name === 'firefox') {
      options.extraPrefsFirefox = {
        'permissions.default.desktop-notification': 1,
        'media.autoplay.default': 0,
      };
    }
    browser = await puppeteer.launch(options);
    if (name === 'chrome') {
      await browser.defaultBrowserContext().overridePermissions(ORIGIN, ['notifications']);
    }
    const page = await browser.newPage();
    page.on('pageerror', (e) => errors.push(`pageerror: ${e.message}`));
    page.on('console', (m) => {
      if (m.type() === 'error') errors.push(`console: ${m.text()}`);
    });
    await page.goto(ORIGIN, { waitUntil: 'load' });
    return page;
  };

  try {
    let page = await open();
    // Without the page none of the checks below can say anything.
    await waitFor(page, 'the page to load', () => !!window.proba?.state?.at_field);

    // 1. database opens
    await check('database opens', () =>
      waitFor(page, 'notes to be an empty array', () => {
        const n = window.proba?.state?.notes;
        return Array.isArray(n) && n.length === 0;
      }),
    );

    if (part === 'text') {
      // 2. typing
      await check('typing', async () => {
        await clickAt(page, 'at_field');
        await type(page, name, TEXT);
        await waitFor(page, `text "${TEXT}"`, textIs, TEXT);
      });

      // 3. correcting
      await check('correcting', async () => {
        const keys = async (...all) => {
          for (const key of all) {
            if ([...key].length > 1) await page.keyboard.press(key);
            else await type(page, name, key);
            await pause();
          }
        };
        await keys('Backspace', 'Backspace', 'Backspace', 'G', 'É', 'P');
        await waitFor(page, `text "${TEXT}"`, textIs, TEXT);
        await keys('ArrowLeft', 'ArrowLeft', 'ArrowLeft', 'ű', 'Backspace', 'Backspace', 'Ó');
        await waitFor(page, `text "${TEXT}" after the arrows`, textIs, TEXT);
        await page.keyboard.down('Control');
        await keys('Home');
        await page.keyboard.up('Control');
        await keys('Ő', 'x', 'ArrowLeft', 'Delete');
        await waitFor(page, `text "${SAVED}"`, textIs, SAVED);
      });

      // The keyboards of phones may do it so: the text comes without key events, or changes before it is final.
      // Only a warning: whether an iPhone is affected has to be tried on one.
      if (name === 'chrome') {
        const session = await page.createCDPSession();
        const compose = async () => {
          for (const text of ['m', 'má', 'mál']) {
            await session.send('Input.imeSetComposition', {
              text,
              selectionStart: text.length,
              selectionEnd: text.length,
            });
            await pause();
          }
          await session.send('Input.insertText', { text: 'mála' });
        };
        const insert = () => session.send('Input.insertText', { text: 'mála' });
        for (const [label, action, afterBackspace] of [
          ['composing', compose, false],
          ['composing after Backspace', compose, true],
          ['inserting', insert, false],
          ['inserting after Backspace', insert, true],
        ]) {
          if (afterBackspace) {
            await type(page, name, 'x');
            await page.keyboard.press('Backspace');
            await pause();
          }
          await action();
          const wanted = `Őmála${TEXT}`;
          const good = await waitFor(page, label, textIs, wanted, 2000).catch(() => false);
          const got = await page.evaluate(() => window.proba.state.text);
          console.log(good ? `chrome ok: ${label}` : `chrome WARNING: ${label} – wanted "${wanted}", got "${got}"`);
          // Back to the saved text, whatever happened.
          await page.keyboard.down('Control');
          await page.keyboard.press('a');
          await page.keyboard.up('Control');
          await pause();
          await type(page, name, SAVED);
          await page.keyboard.down('Control');
          await page.keyboard.press('Home');
          await page.keyboard.up('Control');
          await pause();
          await page.keyboard.press('ArrowRight');
          await pause();
        }
        await check('text is back', () => waitFor(page, `text "${SAVED}"`, textIs, SAVED));
      }

      // 4. saving
      await check('saving', async () => {
        await clickAt(page, 'at_save');
        await waitFor(page, `notes [${SAVED}] and empty text`, notesAndText, { notes: [SAVED], text: '' });
      });

      // 5. reload keeps it
      await check('reload keeps it', async () => {
        await page.reload({ waitUntil: 'load' });
        await waitFor(page, `notes [${SAVED}]`, notesAndText, { notes: [SAVED] });
      });

      // 6. browser restart keeps it (same profile folder)
      await check('browser restart keeps it', async () => {
        await browser.close();
        browser = null;
        page = await open();
        await waitFor(page, `notes [${SAVED}] after restart`, notesAndText, { notes: [SAVED] });
      });

      // 7. many saves, then reload and check order (newest first)
      let expectedNotes = [SAVED];
      await check('many saves', async () => {
        for (let i = 1; i <= SAVES; i++) {
          const note = `jegyzet ${i} őű`;
          await clickAt(page, 'at_field');
          await type(page, name, note);
          await waitFor(page, `text "${note}"`, textIs, note);
          await clickAt(page, 'at_save');
          expectedNotes = [note, ...expectedNotes];
          await waitFor(
            page,
            `${expectedNotes.length} notes`,
            (n) => window.proba?.state?.notes?.length === n,
            expectedNotes.length,
          );
        }
        await page.reload({ waitUntil: 'load' });
        await waitFor(page, `notes ${JSON.stringify(expectedNotes)}`, notesAndText, { notes: expectedNotes });
      });

      try {
        const file = path.join(shotsDir, `proba-${name}.png`);
        await page.screenshot({ path: file });
        console.log(`${name} screenshot: ${file}`);
      } catch (e) {
        console.log(`${name} FAILED: screenshot – ${e.message}`);
        failures++;
      }
    } else {
      // 8. scrolling
      await check('scrolling', async () => {
        const [x, y] = await position(page, 'at_list');
        await page.mouse.move(x, y);
        await page.mouse.wheel({ deltaY: 1500 });
        await waitFor(page, 'firstRow > 5 after scrolling down', () => (window.proba?.state?.firstRow ?? 0) > 5);
        await page.mouse.wheel({ deltaY: -5000 });
        await waitFor(page, 'firstRow === 0 after scrolling back', () => window.proba?.state?.firstRow === 0);
      });

      // 9. gong
      await check('gong', async () => {
        await clickAt(page, 'at_gong');
        await waitFor(page, 'gongs === 1 and gongPeak > 0.01', () => {
          const s = window.proba?.state;
          return s?.gongs === 1 && s.gongPeak > 0.01;
        });
      });

      // 10. notification
      await check('notification', async () => {
        await clickAt(page, 'at_notify');
        await waitFor(page, "notification === 'shown:1'", () => window.proba?.state?.notification === 'shown:1');
      });
    }

    // 11. no errors
    await check('no errors', async () => {
      const error = await page.evaluate(() => window.proba?.state?.error);
      if (error !== undefined) throw new Error(`state.error: ${error}`);
      if (errors.length) throw new Error(errors.join(' | '));
    });
  } catch (e) {
    console.log(`${name} FAILED: page start – ${e.message}`);
    failures++;
  } finally {
    if (browser) await browser.close().catch(() => {});
    await rm(userDataDir, { recursive: true, force: true, maxRetries: 5 }).catch(() => {});
  }
  return failures;
}

async function main() {
  const args = process.argv.slice(2);
  const names = args.length ? args : ['chrome', 'firefox'];
  for (const n of names) {
    if (!(n in EXECUTABLE)) {
      console.error(`Unknown browser: ${n} (use chrome or firefox)`);
      process.exitCode = 2;
      return;
    }
  }
  const shotsDir = process.env.SHOTS || os.tmpdir();
  await mkdir(shotsDir, { recursive: true });

  const serve = spawn('python', ['-X', 'utf8', SERVE, String(PORT)], { stdio: 'inherit' });
  let serveExit = null;
  serve.on('exit', (code) => {
    serveExit = code ?? 'signal';
  });
  try {
    await waitForServer(() => serveExit);
    const failures = await Promise.all(
      names.flatMap((n) => ['text', 'rest'].map((part) => runBrowser(n, part, shotsDir))),
    );
    const total = failures.reduce((a, b) => a + b, 0);
    process.exitCode = total ? 1 : 0;
  } catch (e) {
    console.log(`FAILED: server – ${e.message}`);
    process.exitCode = 1;
  } finally {
    serve.kill();
  }
}

main().catch((e) => {
  console.error(e);
  process.exitCode = 1;
});
