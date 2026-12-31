import { openAppDb } from './data/app-db.svelte';
import { mount } from 'svelte';
import './ui/theme.css';
import App from './App.svelte';

mount(App, { target: document.getElementById('app')! });

void openAppDb();
