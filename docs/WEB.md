# Website

The public landing page is the static site in [`website/`](../website/):
[`index.html`](../website/index.html), [`main.js`](../website/main.js), and
[`styles.css`](../website/styles.css), with [`logo.png`](../website/logo.png),
[`social-card.png`](../website/social-card.png) for link previews, and
[`screenshots/`](../website/screenshots/) for the app captures. There is no
build step and no external runtime.

## Publish

1. In the repository, open **Settings → Pages** and set **Source** to
   **GitHub Actions**.
2. [`.github/workflows/pages.yml`](../.github/workflows/pages.yml) uploads and
   deploys `website/` automatically on pushes to `main`. Keep `.nojekyll` inside
   `website/` so assets are served as-is.
3. The project URL is <https://yoganataa.github.io/zyn-music/>. The canonical
   link, Open Graph URL, and social image in `website/index.html` all use it.

The page fetches `https://api.github.com/repos/Yoganataa/zyn-music/releases/latest`
at runtime (cached in `sessionStorage` for 5 minutes) to show the latest version
tag, exact APK size, and direct download link automatically on every release. If
the request fails, the buttons fall back to the releases page. The CSP allows
only the page's own files plus that API; do not add inline scripts, external
fonts, or third-party requests without changing it deliberately.

## Design rules

- **Hero.** The headline is exactly three lines in both languages. Each `.ln`
  is `white-space: nowrap`; the size uses a container query (`8.2cqw`) so the
  longest line (`on low-RAM phones.`) fits the measured text column. At 320 px
  the third line still has a few pixels of margin. If the copy changes, measure
  the longest line again and retune; do not let it clip or rewrap.
- **First screen.** At 320×640 the headline, subtitle, and **Unduh APK** button
  must fit without scrolling. Check this before publishing; it is the target
  device size.
- **Header.** The desktop nav is hidden below 901 px. The compact download pill
  appears only after scrolling past the hero CTA (never duplicating the hero
  button on the first screen). Both the pill and the language button are 44 px
  tall, the WCAG 2.2 enhanced target size.
- **Screenshots.** Keep the app captures at 720×1280 WebP and keep the HTML
  `width`/`height` attributes in that ratio. The hero image loads with high
  priority; the rest are lazy. Display full uncropped `.phone` frames (`9 / 16`
  aspect ratio) so the floating dock, wave seek bar, and transport controls stay
  visible.
- **Copy.** Every visible string lives in both dictionaries in `main.js` and in
  the Indonesian fallback markup. Queue copy follows the app strings: Riwayat,
  Sedang diputar, Antrean berikutnya, Lanjutkan memutar, Putar otomatis. Do not
  call the radio section "Up Next".
- **Language.** Indonesian is the default in the HTML; the script switches to
  English for a non-Indonesian browser or the stored choice. Set the toggle's
  label and `aria-label` in `applyLang`; never leave an English-only accessible
  name.
- **Motion and effects.** Keep the header blur off on small screens, keep the
  meter to 40 bars there, and keep `prefers-reduced-motion` respected. The site
  targets the same low-RAM phones as the app.
- **Social preview.** `social-card.png` is 1200×630. Update the Open Graph and
  Twitter tags together with the image.

## Evidence

- WCAG 2.2 target size (minimum 24×24; enhanced 44×44):
  <https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html>
- WCAG 2.2 contrast minimum:
  <https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html>
- CSS `clamp()` and `text-wrap`:
  <https://developer.mozilla.org/en-US/docs/Web/CSS/clamp>,
  <https://developer.mozilla.org/en-US/docs/Web/CSS/text-wrap>
- Core Web Vitals and image dimensions:
  <https://web.dev/articles/lcp>, <https://web.dev/articles/cls>
- GitHub Pages publishing source:
  <https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site>
- Open Graph protocol and the X large image card:
  <https://ogp.me/>,
  <https://developer.x.com/en/docs/x-for-websites/cards/overview/summary-card-with-large-image>
- `prefers-reduced-motion` and `backdrop-filter`:
  <https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion>,
  <https://developer.mozilla.org/en-US/docs/Web/CSS/backdrop-filter>

## Verify

```bash
python3 -m http.server 8765 --directory website
```

Open <http://127.0.0.1:8765/> at 1440, 390, and 320 px wide, in Indonesian and
English. Check the three hero lines, the 320×640 first screen, the queue copy,
the version in the download button, and that every image loads. Run
`bash scripts/check-docs.sh` before committing.
