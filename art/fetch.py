import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

AGENT = {'User-Agent': 'dumbtv-art-fetch/0.1 (https://github.com/humblemuzzu/dumbtv)'}
WORKS = [
    ("Trouvelot - The great comet of 1881 - 1881.jpg", "The Great Comet of 1881", "E. L. Trouvelot", "1881"),
    ("Trouvelot - Jupiter 1880.tif", "The Planet Jupiter", "E. L. Trouvelot", "1880"),
    ("Trouvelot - Mare Humorum - 1875.jpg", "Mare Humorum", "E. L. Trouvelot", "1875"),
    ("Trouvelot - Partial eclipse of the moon - 1874.jpg", "Partial Eclipse of the Moon", "E. L. Trouvelot", "1874"),
    ("Trouvelot - The planet Saturn - 1874.jpg", "The Planet Saturn", "E. L. Trouvelot", "1874"),
    ("Trouvelot - Solar protuberances - 1873.jpg", "Solar Protuberances", "E. L. Trouvelot", "1873"),
    ("Trouvelot - Part of the Milky Way.jpg", "Part of the Milky Way", "E. L. Trouvelot", "1874"),
    ("Cellarius Harmonia Macrocosmica - Scenographia Systematis Copernicani.jpg",
     "Scenographia Systematis Copernicani", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Planisphaerium Braheum.jpg", "Planisphaerium Braheum", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Corporum Coelestium Magnitudines.jpg",
     "Corporum Coelestium Magnitudines", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Theoria Lunae.jpg", "Theoria Lunae", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Typus Selenographicus Lunae Phases.jpg",
     "Typus Selenographicus", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Coeli Stellati Christiani Haemisphaerium Prius.jpg",
     "Coeli Stellati Christiani", "Andreas Cellarius", "1660"),
    ("Cellarius Harmonia Macrocosmica - Planisphaerium Copernicanum.jpg",
     "Planisphaerium Copernicanum", "Andreas Cellarius", "1660"),
    ("Vincent van Gogh - Starry Night - Google Art Project.jpg", "The Starry Night", "Vincent van Gogh", "1889"),
    ("The planet Mars. Lowell Observatory, Arizona, 1894. (2) (IA dr the-planet-mars-lowell-observato",
     "The Planet Mars", "Percival Lowell", "1894"),
    ("Pillars of creation 2014 HST WFC3-UVIS full-res denoised.jpg", "Pillars of Creation", "Hubble Space Telescope", "2014"),
    ("NASA Unveils Celestial Fireworks as Official Hubble 25th Anniversary Image.jpg",
     "Westerlund 2", "Hubble Space Telescope", "2015"),
    ("Carina Nebula in visible light (captured by the Hubble Space Telescope).jpg",
     "Carina Nebula", "Hubble Space Telescope", "2007"),
    ("Pillars of Creation (NIRCam and MIRI Composite Image) (01GK2KKTR81SGYF24YBGYG7TAP).png",
     "Pillars of Creation, Infrared", "James Webb Space Telescope", "2022"),
    ("NASA Earthrise AS08-14-2383 Apollo 8 1968-12-24.jpg", "Earthrise", "Apollo 8, William Anders", "1968"),
    ("Earthrise over Compton crater -LRO full res.jpg", "Earthrise over Compton Crater", "Lunar Reconnaissance Orbiter", "2015"),
]


def get(url, timeout):
    for attempt in range(5):
        try:
            return urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=timeout).read()
        except urllib.error.HTTPError as e:
            if e.code != 429:
                raise
            time.sleep(20 * (attempt + 1))
    raise RuntimeError('rate limited: ' + url)


def api(**params):
    params.update(format='json', action='query')
    return json.loads(get('https://commons.wikimedia.org/w/api.php?' + urllib.parse.urlencode(params), 30))


def main():
    rows = []
    for n, (name, title, artist, date) in enumerate(WORKS, 1):
        if not name.endswith(('.jpg', '.tif', '.png')):
            found = api(list='search', srsearch='intitle:"' + name[:60] + '"', srnamespace=6, srlimit=1)
            name = found['query']['search'][0]['title'][5:]
        info = api(titles='File:' + name, prop='imageinfo', iiprop='url|extmetadata', iiurlwidth=3200,
                   iiextmetadatafilter='LicenseShortName')
        page = list(info['query']['pages'].values())[0]
        if 'imageinfo' not in page:
            print('missing', name, file=sys.stderr)
            continue
        image = page['imageinfo'][0]
        licence = image['extmetadata'].get('LicenseShortName', {}).get('value', '')
        if 'public domain' not in licence.lower():
            print('skipped, not public domain:', licence, name, file=sys.stderr)
            continue
        out = '%02d-%s.jpg' % (n, re.sub(r'[^a-z0-9]+', '-', title.lower()).strip('-')[:40])
        if not os.path.exists(out):
            with open(out, 'wb') as f:
                f.write(get(image.get('thumburl') or image['url'], 120))
            time.sleep(3)
        rows.append('\t'.join([out, title, artist, date]))
        print(out, os.path.getsize(out) // 1024, 'KB')
    with open('art.txt', 'w', encoding='utf-8') as f:
        f.write('\n'.join(rows) + '\n')


if __name__ == '__main__':
    main()
