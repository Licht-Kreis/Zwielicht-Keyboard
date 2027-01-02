# Privacy

Zwielicht Keyboard has no analytics, no ads and no trackers, and no account.

| What | Where it goes |
| --- | --- |
| What you type | Ordinary typing stays on the device unless you use an online feature below. Restore holds up to 2,000 UTF-16 units of deleted text in memory for the current editor. It is disabled for private, password and no-personalised-learning fields. |
| What the keyboard learns (word counts, which word follows which) | Only the phone's private storage; never learned in password fields or when the app asks for no personalised learning; exportable and erasable in *Settings → Suggestions*. |
| Japanese conversion history | Readings, chosen text, preceding accepted Japanese conversions and their counts are stored locally and included in user-created backups. The keyboard uses its own accepted conversions as context keys. Incognito, per-app private typing, disabled learning and editors requesting no personalised learning disable both learning and ranking from this history. Enabled dictionary imports remain available. Erase history in *Settings → Japanese conversion → Forget what I chose*. |
| Clipboard history (text, pictures) | Only the phone's private storage; not recorded from password fields or items marked sensitive; the limit is yours. To avoid re-importing dismissed text, the keyboard stores up to 50 SHA-256 fingerprints in the clipboard folder. These can still identify predictable values. |
| GIFs | The search word goes to the source you chose (GIPHY, Tenor, Klipy, Imgur or your own service; no user identifier is sent), only when you open the GIF panel. A folder on the phone sends nothing. |
| Translation | The text you translate goes to the service you chose (Google by default), only when you translate; disabled in password fields. |
| Voice typing | Handled by the speech recogniser of your phone (which may use the internet unless you set "On this phone only"); the keyboard receives text only. |
| Smart correction | Runs on the phone. It uses where you tapped only while the word is being typed and keeps nothing of it; what it keeps, in the same private file as the learned words, are the corrections you undid. Erased with the learned words in *Settings → Suggestions*. |
| Calibration | The taps of the calibration sentences are used on the phone to compute a touch correction (a few numbers) and are then discarded. Only those numbers are stored, in the private storage; *Settings → Size and layout* removes them. |
| Updates | Every 12 hours (if you leave it on) and when you press *Check now*, the app asks GitHub for the latest release and the changelog of this keyboard's own repository, and nothing else. The request carries no identifier of you or your phone. The new version is downloaded only when you tap the button, and installed only if Android finds it signed with the same key as this one. Switch it off in *Settings → Updates*. |
| Backup | A file you make yourself and store where you choose; it holds your settings, learned words, clipboard and the keys of the services you use. The app never sends it anywhere. |
| Colour follows the app (optional) | An accessibility service looks at a strip of the screen above the keyboard and keeps one average colour in memory. It reads no text or content and sends nothing. Off until you turn it on. |

Android system backup and device transfer are disabled. App-created backups can include named profiles and clipboard fingerprints. Older exports may include dismissed text in plain form.

**Make an encrypted backup** protects a manual export with your password. Each .zwkb file uses a fresh salt and nonce, PBKDF2-HMAC-SHA256 with 600,000 iterations and AES-256-GCM. Restore verifies the file before reading the archive. The app cannot recover a lost password.

Ordinary ZIP exports and scheduled backups remain unencrypted. Store them in a private location. Creating an encrypted copy leaves existing files unchanged.
