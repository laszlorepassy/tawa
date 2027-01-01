# Tawa: user guide

[Back to the README](../README.md) · [Magyarul](guide.hu.md)

Tawa runs in the browser: open [tawa.repassylaszlo.hu](https://tawa.repassylaszlo.hu). Its screens are the same on a phone and on a computer.

## The screens

At the bottom of the screen (on the left in a wide window) are four buttons:

- **My practices**: your practices. A tap opens a practice's page.
- **Reminders**: what is due today, and what you have answered.
- **History**: your records, as charts and a calendar.
- **More**: *Backup and restore*, *Sync*, *Settings* and *About*.

## Practices

Add a practice with **New practice**. Choose its type:

- **Timed sitting**: with a timer, from 1 to 180 minutes (5 by default). Each practice has its own length.
- **Counted practice (in malas)**: you count malas. One mala is 108.
- **Without a timer**: you only mark that it was done.

You can give a practice reminder times, a daily goal, or a weekly goal (on how many days a week). Use **Practice templates** to start from a common practice, then change anything you like before you save.

Tap **Edit** on a practice's page to change it. **Archive** and **Delete** are at the bottom of the editor. Archived practices are under **Archived practices**, where you can **Un-archive** them. **Delete** removes a practice and its records for good. **Change order** at the top of **My practices** sets the order of the list.

**Open practice** (at the end of **My practices**) is a simple timer. It records nothing.

## Reminders

Each reminder time comes up on the **Reminders** screen, for today or a past day. Tap **Answer** to say what you did:

- **I'm practicing now** starts the sitting.
- **I did it** or **I will skip it** records the answer.
- **I will practice later** leaves the time open.

A reminder also pops up while Tawa is open, with **Yes**, **No** and **Later**. **Yes** for a timed practice means **Begin**. **Later** keeps the reminder open on the **Reminders** screen.

Under **Settings**, in *Reminders*, **Pause** stops all reminders for now, and **Sound** turns the sound of reminders on or off.

**Come-back reminder** (in *Settings*) can remind you after 3, 7 or 14 days without practice. It is off at first.

### When Tawa is closed

A web page can only speak while it is open. So:

- **While the page is open but not in front**, a notification comes, if you allow notifications (**Settings**, *The app*, **Notifications**).
- **While the app is closed**, notifications come too: once you allow notifications and have a reminder, Tawa turns on **Reminders while closed** by itself. You can turn it off in *Settings*. Tawa then sends the times of your reminders for the next 3 days to the sync server, but not the names of your practices. If you do not open Tawa for 3 days, the reminders stop.
- **On an iPhone**, this works only in the app on the Home Screen.
- Reminders less than 5 minutes apart give one notification.
- A reminder more than an hour late is not announced. It waits on the **Reminders** screen.
- A notification has no buttons. A tap opens Tawa, where you answer.

## Sitting timer

On a timed practice's page, tap **Begin**. The timer shows the time left in a ring that slowly empties. You can **Pause** it, and **Stop** it early.

- A sitting shorter than a minute is not recorded.
- When it ends, Tawa shows what was recorded. A sitting stopped early counts towards the daily goal only if you tick **Count it towards the daily goal**. You can also add a **Note**.
- In *Settings*, under *Sittings*, you choose the signal (**Chime**, **Vibration**, or both), the start and end sounds, and a **Gong during the sitting**: halfway, or every 5 to 60 minutes.
- **Opening prayer (refuge and intention)** and **Closing prayer (dedication of merit)** are optional and off by default. You can change their texts.

## Malas

On a counted practice's page you see today's malas and the total. Tap **+1 mala** to add one. **Change malas** corrects today's number, or the number of an earlier day.

**Mantra counter** counts with a tap anywhere on the screen. The phone vibrates when a mala is full, if the device can vibrate. Its help is behind the question mark.

**Earlier malas** lets you add malas counted before you used Tawa. **Total goal** is a number you set for the whole total, such as 100,000.

## History

**History** shows a bar chart for each practice, in **Days**, **Weeks**, **Months** or **Calendar**. Choose **All** or one practice. Tap a day in the calendar to see what was done, change it, or add what you forgot to record.

Each practice's page has **Notes**, which lists everything you wrote about your sittings. You can search them.

## Install

### On a computer, or on Android with Chrome or Edge

Open *Settings*, *The app*, and tap **Install** next to **Install Tawa**. Or use the install button of the browser's address bar. Then Tawa has its own icon and window, and works without a network.

### On an iPhone

Open Tawa in Safari. Tap **Share** (the square with an arrow), then **Add to Home Screen**. Open Tawa from the Home Screen. Only then can it send reminders while closed.

## Sync

Sync keeps the same records on several devices, such as your phone and your computer.

1. On the first device, open **More**, **Sync**, and tap **Connect another device**. It shows a QR code, and the same code as text.
2. On the other device, open **More**, **Sync**, and tap **Scan a code** (with the camera, or a photo of the code), or **Enter a code** and paste the text.

Keep the first window open until the other device has connected. What the devices have is put together, not replaced. To add a third device, connect it to any device that is already connected.

- **While both are open on the same network**, changes go straight from one device to the other. The server gets one encrypted copy 60 seconds later.
- **Otherwise**, changes are saved, encrypted, on the server. The other devices take them when they open Tawa, and within 10 minutes while it is open.
- **Sync now** starts a sync at once. **Sync log** shows the last connections and errors.
- **Disconnect this device** stops the sync of this device only. It keeps what it has, and the others stay connected.

Keep the code to yourself. Whoever has it can read your records.

## Backup and restore

Open **More**, **Backup and restore**.

- **Save to a file** saves all your practices, records and settings in one file.
- **Restore from a backup** replaces everything on this device with the file. Before that, Tawa saves the present data. **Undo** brings it back at once, and **Bring back the data from before the last restore** brings it back later.
- **Export to Markdown** saves the days you choose as tables.
- **Daily backup to a folder** (*Backup and restore*, on a computer in Chrome or Edge): choose a folder once, for example one that Google Drive, OneDrive or Dropbox keeps in step, and Tawa saves into it every day it is open. The last 30 daily files are kept. Tawa tells you if the browser asks for permission again. The files are not encrypted.
- **Weekly backup reminder** (in the same place) is on from the start. When a week has passed without a backup, Tawa offers to save a file; it downloads nothing by itself.

## Privacy

- **Your data stays with you.** Tawa has no account, no ads and no analytics. Your records are kept in the browser on your device.
- **Sync is encrypted end to end.** The sync server, a small relay the author runs on Cloudflare, stores only encrypted data. The key is only in your codes, so the server cannot read your records. It forgets the stored copy when no device has connected for 90 days. Like any server, it sees your internet address and when devices connect. Its source is [here](../relay/relay.js).
- **Reminders while closed** give the server only the times, not the names of your practices.
- **Backup files are not encrypted.** Anyone who can open the file can read it. Keep it somewhere safe.
- **The camera** reads the code on your device only. The picture is not kept.
- **Permanent storage** (in *Settings*, *The app*) asks the browser to keep your data, so it is not deleted by itself. Tap **Allow**.

## Coming from the old app

The Android, Windows and Linux apps are discontinued. To move your data:

1. In the old app, open **More**, **Backup and restore**, and tap **Export data**. Save the file.
2. Here, open **More**, **Backup and restore**, and tap **Restore from a backup**. Choose the file.

The restore replaces all data here, so do it on a new Tawa.
