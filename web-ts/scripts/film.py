"""The pictures and captions of the two-minute demo on the website's Tawa page.

With the app served (npm run dev), and Python with playwright and pillow:

    python web-ts/scripts/film.py <folder of the website's sources> [http://localhost:5173/]

It writes static/img/tawa/{hu,en}/*.webp and data/tawa_film.yaml there. The data shown is made up here.
"""

import datetime
import io
import json
import pathlib
import sys

from PIL import Image
from playwright.sync_api import sync_playwright

SITE = pathlib.Path(sys.argv[1])
URL = sys.argv[2] if len(sys.argv) > 2 else 'http://localhost:5173/'
TEXTS = json.loads((pathlib.Path(__file__).parent.parent / 'src' / 'texts.json').read_text(encoding='utf-8'))
WIDTH, HEIGHT = 400, 780
LANGUAGES = {'hu': 'hu-HU', 'en': 'en-US'}

# name, seconds, part of the film it opens, captions (none: the one before stays)
SCENES = [
    ('practices', 6.5, ('A három fő oldal', 'The three main pages'),
     ('A Gyakorlatok oldalon van minden, amit gyakorolsz. Itt most egy napi nyolcszor öt perces gyakorlat látható. Lent válthatsz az oldalak között.',
      'My practices holds everything you practise. This one is five minutes, eight times a day. Switch between the pages at the bottom.')),
    ('reminders', 7, None,
     ('Az Emlékeztetők oldal a napot mutatja: ma mi van már meg, és mikor jön a következő. A választott időpontokban a Tawa szól neked.',
      'Reminders shows your day: what is already done, and when the next one is due. Tawa reminds you at the times you choose.')),
    ('statistics', 5.5, None,
     ('A Történet oldalon látod, melyik nap mennyit gyakoroltál.',
      'History shows how much you practised each day.')),
    ('zazen-list', 4, ('Ülés felvétele és indítása', 'Adding and starting a sitting'),
     ('Vegyünk fel egy új gyakorlatot. Nyomd meg a három pontot.', 'Let’s add a new practice. Tap the three dots.')),
    ('zazen-menu', 3, None, ('Válaszd az Új gyakorlat sort.', 'Choose New practice.')),
    ('zazen-new', 4.5, None,
     ('Kitöltheted magad is, de a legegyszerűbb egy kész mintából indulni.',
      'You can fill it in yourself, but the easiest way is to start from a template.')),
    ('zazen-templates', 5, None,
     ('Legyen például a zazen: 25 perces ülések, reggel és este emlékeztetővel.',
      'Let’s take Zazen: 25-minute sittings, with a reminder in the morning and in the evening.')),
    ('zazen-form', 4.5, None,
     ('Minden ki van töltve, de bármit átírhatsz. Ha jó így, mentsd el.',
      'It is all filled in, but you can change anything. When it looks right, save it.')),
    ('zazen-page', 7, None,
     ('A gyűrűre koppintva állítod a hosszát, alatta a hangok és az imák. Az ülést a Kezdem gomb indítja.',
      'Tap the ring to set the length; the sounds and the prayers are under it. Begin starts the sitting.')),
    ('sitting-start', 2.5, None,
     ('Az ülést hangtál nyitja és zárja, a gyűrű pedig lassan elfogy.',
      'A singing bowl opens and closes the sitting, and the ring slowly empties.')),
    ('sitting-middle', 3.5, None, None),
    ('sitting-done', 5, None,
     ('A végén a Tawa magától feljegyzi az ülést. Ha szeretnél, írj hozzá megjegyzést.',
      'At the end Tawa records the sitting by itself. You can add a note if you like.')),
    ('mantra-menu', 4, ('Mantrák számolása', 'Counting mantras'),
     ('Most vegyünk fel egy mantrát. Ugyanúgy indul: három pont, Új gyakorlat.',
      'Now let’s add a mantra. It starts the same way: three dots, New practice.')),
    ('mantra-templates', 4.5, None,
     ('A minták közül legyen az Avalokitésvara, ezt málában számoljuk.',
      'From the templates, take Avalokiteshvara, which is counted in malas.')),
    ('mantra-form', 2.5, None, ('Mentsd el.', 'Save it.')),
    ('mantra-page', 3.5, None, ('Lent koppints a Mantraszámlálóra.', 'Tap Mantra counter at the bottom.')),
    ('count-0', 3, None,
     ('Minden elmondott mantránál koppints egyet, bárhová.', 'Tap once for every mantra you say, anywhere on the screen.')),
    *[(f'count-{n}', 0.8, None, None) for n in range(1, 6)],
    ('count-105', 0.8, None,
     ('Száznyolc mantra egy málá. Amikor körbeér, a Tawa feljegyzi, és elölről kezdi a számolást.',
      'A mala is 108 mantras. When the ring is full, Tawa records it and starts counting again.')),
    ('count-106', 0.8, None, None),
    ('count-107', 0.8, None, None),
    ('count-108', 5, None, None),
    ('mala-page', 5.5, None,
     ('Ha igazi málán számolsz, elég körönként egyszer megnyomni ezt: +1 málá.',
      'If you count on a real mala, just tap this once per round: +1 mala.')),
    ('mala-added', 3.5, None,
     ('Ma már két málá van meg. Nézzük meg a történetben is.', 'That makes two malas today. Let’s see them in the history too.')),
    ('statistics-after', 4, None,
     ('A Történet oldalon fent kiválaszthatod, melyik gyakorlatot szeretnéd látni.',
      'At the top of History you can choose which practice to see.')),
    ('statistics-mantra', 4, None, ('Ez pedig a mai két málá.', 'And these are today’s two malas.')),
    ('more', 4, ('Szinkronizálás', 'Syncing'),
     ('Több eszközöd van? A További oldalon nyisd meg a Szinkronizálást.', 'Do you have more than one device? On the More page, open Sync.')),
    ('sync', 4, None, ('Válaszd a Másik eszköz csatlakoztatása sort.', 'Choose Connect another device.')),
    ('sync-code', 8, None,
     ('Megjelenik egy kód. A másik telefonon olvasd be a Kód beolvasása sorral, számítógépen pedig másold be a szövegét. Ezután az eszközök maguktól frissítik egymást.',
      'A code appears. On another phone, read it with Scan a code; on a computer, choose Enter a code and paste the text. From then on the devices keep each other up to date.')),
]


def backup():
    """One practice, five minutes eight times a day, sat for the last days and twice today."""
    today = datetime.date.today()
    entries = []
    for back, count in enumerate([2, 6, 8, 5, 7, 8, 4, 6, 8, 7, 3, 5]):
        day = today - datetime.timedelta(days=back)
        entries += [dict(date=day.isoformat(), slotId=i + 1, status='COMPLETED', answeredAt=f'{day}T{6 + i:02d}:00:00Z',
                         source='IN_APP', minutes=5, minuteOfDay=(8 + i) * 60) for i in range(count)]
    slots = [dict(id=i + 1, minuteOfDay=(8 + 2 * i if i < 4 else 9 + 2 * i) * 60, enabled=True) for i in range(8)]
    practice = dict(id=1, name='Guru yoga', colorArgb=-10453621, notes=None, archived=False, archivedAt=None,
                    createdAt=f'{today - datetime.timedelta(days=20)}T08:00:00Z', slots=slots, entries=entries,
                    timerMinutes=5, practiceType='TIMED', dailyGoal=8, malaOffset=0, mantraOrder=None)
    return dict(format='tawa.backup', formatVersion=2, exportedAt=f'{today}T08:00:00Z', exportedAtZone='SYSTEM',
                practices=[practice], settings={})


def film(browser, language):
    text = TEXTS[language]
    folder = SITE / 'static' / 'img' / 'tawa' / language
    folder.mkdir(parents=True, exist_ok=True)
    context = browser.new_context(viewport={'width': WIDTH, 'height': HEIGHT}, device_scale_factor=2,
                                  locale=LANGUAGES[language], color_scheme='light')
    # No notes over the app: the storage counts as kept and the notifications as allowed.
    context.add_init_script("navigator.storage.persisted = async () => true;"
                            "Object.defineProperty(Notification, 'permission', { get: () => 'granted' });")
    page = context.new_page()
    # The code of the last scene opens no real room on the relay.
    page.route_web_socket('wss://**', lambda socket: None)
    page.clock.install(time=datetime.datetime.combine(datetime.date.today(), datetime.time(10, 5)))
    page.goto(URL)
    taps = {}

    def wait(milliseconds=900):
        page.wait_for_timeout(milliseconds)

    def button(key, exact=True):
        return page.get_by_role('button', name=text[key], exact=exact).first

    def item(key):
        return page.get_by_role('menuitem', name=text[key])

    def nav(key):
        return page.locator('nav').get_by_role('button', name=text[key])

    def shot(name, tap=None):
        """Saves the screen; [tap] is what flashes on it, kept in per mille of the screen."""
        wait(500)
        if tap is not None:
            box = tap.bounding_box()
            taps[name] = [max(4, round((box['x'] - 4) / WIDTH * 1000)), max(4, round((box['y'] - 4) / HEIGHT * 1000)),
                          min(996, round((box['x'] + box['width'] + 4) / WIDTH * 1000)),
                          min(998, round((box['y'] + box['height'] + 4) / HEIGHT * 1000))]
        picture = Image.open(io.BytesIO(page.screenshot(animations='disabled'))).convert('RGB')
        picture.save(folder / f'{name}.webp', quality=86, method=6)

    def press(target):
        target.click()
        wait()

    wait(2000)
    press(button('start_restore'))
    page.locator('input[type=file]').set_input_files(
        files=[dict(name='demo.json', mimeType='application/json', buffer=json.dumps(backup()).encode())])
    wait()
    press(button('portability_import_confirm_action'))
    # A fresh load: no message of the restore stays on the screen.
    page.goto(URL)
    wait(2000)

    press(nav('menu_practices'))
    shot('practices', nav('menu_practices'))
    press(nav('menu_reminders'))
    shot('reminders', nav('menu_reminders'))
    press(nav('menu_statistics'))
    shot('statistics', nav('menu_statistics'))

    press(nav('menu_practices'))
    shot('zazen-list', button('practice_list_more_options'))
    press(button('practice_list_more_options'))
    shot('zazen-menu', item('practice_list_add_practice'))
    press(item('practice_list_add_practice'))
    shot('zazen-new', button('presets_title'))
    press(button('presets_title'))
    zazen = page.locator('dialog[open] button').filter(has_text=text['preset_zazen']).first
    shot('zazen-templates', zazen)
    press(zazen)
    shot('zazen-form', button('practice_editor_save'))
    press(button('practice_editor_save'))
    shot('zazen-page', button('timer_begin'))
    button('timer_begin').click()
    wait(600)
    shot('sitting-start')
    page.clock.fast_forward('09:40')
    page.clock.run_for(1500)
    shot('sitting-middle')
    page.clock.fast_forward('15:20')
    page.clock.run_for(1500)
    shot('sitting-done', button('timer_close'))
    press(button('timer_close'))
    if not page.get_by_role('button', name=text['practice_list_more_options']).count():
        press(button('action_back'))

    press(button('practice_list_more_options'))
    shot('mantra-menu', item('practice_list_add_practice'))
    press(item('practice_list_add_practice'))
    press(button('presets_title'))
    mantra = page.locator('dialog[open] button').filter(has_text=text['preset_avalokiteshvara']).first
    mantra.scroll_into_view_if_needed()
    shot('mantra-templates', mantra)
    press(mantra)
    shot('mantra-form', button('practice_editor_save'))
    press(button('practice_editor_save'))
    counter = button('mantras_counter', exact=False)
    shot('mantra-page', counter)
    press(counter)
    press(button('action_dismiss'))
    count = button('mantras_count_one')
    box = count.bounding_box()
    centre = page.locator('.ring')
    shot('count-0', centre)
    done = 0
    for upto in [1, 2, 3, 4, 5, 105, 106, 107, 108]:
        while done < upto:
            page.mouse.click(box['x'] + box['width'] / 2, box['y'] + box['height'] / 2)
            done += 1
            page.wait_for_timeout(40)
        wait(900)
        shot(f'count-{upto}')
    press(button('action_back'))
    add = button('mantras_add_one')
    shot('mala-page', add)
    press(add)
    shot('mala-added')

    press(nav('menu_statistics'))
    chip = page.get_by_role('button', name=text['preset_avalokiteshvara']).first
    chip.scroll_into_view_if_needed()
    shot('statistics-after', chip)
    press(chip)
    shot('statistics-mantra')

    press(nav('menu_more'))
    sync = page.get_by_role('button', name=text['sync_title']).first
    shot('more', sync)
    press(sync)
    show = page.get_by_role('button', name=text['sync_show_code']).first
    shot('sync', show)
    press(show)
    wait(1500)
    shot('sync-code')
    context.close()
    return taps


def quoted(value):
    return json.dumps(value, ensure_ascii=False)


def scenes(taps):
    lines = ['# A Tawa ismertetőjének jelenetei. img: a kép neve a static/img/tawa/<nyelv>/ mappában; tap: a képváltás után',
             '# kétszer felvillanó hely (bal, felső, jobb, alsó, ezrelékben), tap_en: ugyanez az angol képen, ha máshol van;',
             '# s: másodperc; part: új rész címe. Üres felirat: marad az előző.',
             '# A képeket és ezt a fájlt a Tawa tárolójában a web-ts/scripts/film.py készíti.', 'scenes:']
    for name, seconds, part, captions in SCENES:
        lines += [f'  - img: {name}', f'    s: {seconds}']
        tap, english = taps['hu'].get(name), taps['en'].get(name)
        if tap:
            lines.append(f'    tap: {tap}')
            if english != tap:
                lines.append(f'    tap_en: {english}')
        if part:
            lines.append(f'    part: {{ hu: {quoted(part[0])}, en: {quoted(part[1])} }}')
        if captions:
            lines += [f'    hu: {quoted(captions[0])}', f'    en: {quoted(captions[1])}']
    return '\n'.join(lines) + '\n'


with sync_playwright() as playwright:
    browser = playwright.chromium.launch(channel='msedge')
    taps = {language: film(browser, language) for language in LANGUAGES}
    browser.close()

(SITE / 'data' / 'tawa_film.yaml').write_text(scenes(taps), encoding='utf-8', newline='\n')
for language in LANGUAGES:
    used = {f'{scene[0]}.webp' for scene in SCENES}
    for old in (SITE / 'static' / 'img' / 'tawa' / language).glob('*.webp'):
        if old.name not in used:
            old.unlink()
print('Ready:', len(SCENES), 'scenes,', sum(scene[1] for scene in SCENES), 'seconds')
