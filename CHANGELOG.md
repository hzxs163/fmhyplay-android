# Changelog

Only the current version is kept here: each `vX.Y.Z` tag publishes the TV and Android APKs, and this section becomes the release notes.

## 2.28.0

### ✨ New
- **Continue watching opens the title's page**: a card now shows the title with **Resume** on the site you used (at your place, or the next episode) and **Restart**, and the list of sites below lets you watch it somewhere else.
- **Your sites first**: on a title's page your favorites come first, then the sites you played the most titles on. Hold a site and pick **Move** to set the order yourself (Left / Right and OK on a TV, tap the place on a phone); your order is kept.
- **One language button in the player**: its badge says what is playing (ENG, HIN, or SUB / DUB on anime). It lists the video's own audio tracks one by one, then the site's other languages. Sub / Dub opens a list now.
- **Speed is a button in the player**, on TV, phone and the desktop apps.
- **Download speed under the loading spinner** while a video buffers.
- **Subtitle timing is remembered**: a subtitle you picked comes back lined up for that movie or episode, also after a quality or server change, with no new sync. A new subtitle says "Syncing subtitles…" at the top while it is lined up.
- **Subtitle search mixes its sources**: files from every source show near the top, also when you set your own subtitle addon.
- **Phone player**: the buttons are spread evenly, Quality and Download moved into More, and Previous / Next sit beside the play button.
- **Recent searches on a TV** are buttons under the search box, so the remote reaches them without the keyboard.

### 🐛 Fixed
- **Opening a title froze the screen for a second or two**: the title's page now opens at once. Coming back to Home and opening the Sports tab no longer stall either.
- **Back from the player opened the player again** on sites whose page loads another stream when it wakes up. The page now waits for the AnantPlayer button.
- **Two language buttons with different lists** on movies: there is one now.
- **The app's own "AnantPlayer" button showed up as a server or language** on some sites.
- **Server names and page buttons listed as languages**: only real languages (and Sub / Dub) are listed.
- **The language, HD and CC badges had different sizes**: they match now.
- **The site lists were downloaded again on every screen** when one of your lists could not be reached. That is tried once an hour at most.
