import { openAppDb } from './data/app-db.svelte';
import { mount } from 'svelte';
import './ui/theme.css';
import App from './App.svelte';
import { startInstallWatch } from './pwa/install.svelte';
import { registerServiceWorker } from './pwa/updates.svelte';

// The browser offers its install prompt early, so it is listened for before the page is drawn.
startInstallWatch();
registerServiceWorker();

mount(App, { target: document.getElementById('app')! });

void openAppDb();
