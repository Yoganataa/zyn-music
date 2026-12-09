"use strict";

(() => {
  const REPO = "Yoganataa/zyn-music";
  const RELEASES_URL = `https://github.com/${REPO}/releases/latest`;
  const API_URL = `https://api.github.com/repos/${REPO}/releases/latest`;
  const ALLOWED_DOWNLOAD_PREFIX = `https://github.com/${REPO}/releases/download/`;
  const FETCH_TIMEOUT_MS = 8000;
  const RELEASE_CACHE_KEY = "zyn-latest-release";
  const RELEASE_CACHE_TTL_MS = 5 * 60 * 1000;
  const LANG_KEY = "zyn-lang";

  const I18N = {
    id: {
      skip: "Lewati ke konten",
      "meta.title": "Zyn – YouTube Music ringan untuk Android RAM kecil",
      "nav.label": "Navigasi utama",
      "nav.how": "Cara kerja", "nav.feat": "Fitur", "nav.trust": "Privasi", "nav.install": "Instal",
      "lang.toEn": "Ganti ke bahasa Inggris", "lang.toId": "Ganti ke bahasa Indonesia",
      "h.l1": "Musik YouTube", "h.l2": "ringan dan mulus", "h.l3": "di HP RAM kecil.",
      "h.sub": "Pemutar YouTube Music untuk Android 7–10 dengan RAM 2–3 GB. Ringan, tanpa akun, dan tanpa iklan.",
      "cta.download": "Unduh APK", "cta.header": "Unduh", "cta.source": "Lihat kode di GitHub", "cta.ask": "Tanya di GitHub Discussions",
      "h.fact1": "Gratis & GPL-3.0", "h.fact2": "Android 7.0+", "h.size": "Sekitar 3 MB",
      "alt.home": "Beranda Zyn dengan chip mood, kartu akses cepat, Quick picks, dan mini player",
      "m.aria": "Zyn memakai sekitar 46 MB dari 1,8 GB RAM saat diam, sekitar 2,5 persen.",
      "m.left": "RAM saat diam", "m.midv": "~0,8 dtk", "m.mid": "Waktu buka aplikasi", "m.rn": "1,8 GB", "m.right": "RAM Redmi 4A (2016)",
      "m.note": "Hanya sekitar 2,5% dari total RAM 1,8 GB pada Redmi 4A (2016).",
      "how.tabs": "Pratinjau setup dan pengaturan", "how.t1": "Setup", "how.t2": "Pengaturan",
      "how.title": "Otomatis pas untuk HP‑mu",
      "how.p1": "Saat pertama dibuka, Zyn mengenali kelas perangkat dan mengatur kualitas sampul, cache, serta animasi seperlunya.",
      "how.b1": "Mode lite otomatis aktif di HP RAM kecil.",
      "how.b2": "Setup 3 langkah: cek perangkat, pilih genre, pilih artis.",
      "how.b3": "Semua pengaturan bisa diubah manual kapan saja.",
      "alt.setup": "Setup pertama dengan radar perangkat dan pilihan seed rekomendasi",
      "alt.settings": "Pengaturan dengan kartu sakelar cepat dan baris Pemutaran dan Tampilan",
      "feat.title": "Nyaman dipakai setiap hari",
      "g.t": "Tanpa jeda antar lagu",
      "g.p": "Lagu berikutnya disiapkan lebih awal agar musik terus mengalir tanpa hening.",
      "g.b1": "Gapless aktif bawaan, 0% patah-patah saat ganti lagu.",
      "g.b2": "Pilihan crossfade 6 detik, fade singkat, atau pindah langsung.",
      "g.b3": "Seek bar gelombang dan kontrol penuh di notifikasi.",
      "alt.player": "Pemutar penuh dengan sampul, seek bar gelombang, dan kontrol",
      "ly.t": "Lirik karaoke tersinkron",
      "ly.p": "Lirik dari LRCLIB tampil langsung di layar pemutar tanpa pindah aplikasi.",
      "ly.b1": "Baris yang dinyanyikan disorot dan bergulir otomatis.",
      "ly.b2": "Ketuk baris mana saja untuk lompat ke bagian itu.",
      "ly.b3": "Tetap berjalan ringan di mode lite.",
      "alt.lyrics": "Lirik tersinkron dengan baris karaoke aktif yang disorot",
      "q.t": "Antrean yang tidak hilang",
      "q.p": "Urutan lagu tetap tersimpan rapi meski aplikasi ditutup oleh sistem Android.",
      "q.b1": "Terbagi rapi: Riwayat, Sedang diputar, Antrean berikutnya, Lanjutkan memutar, dan Putar otomatis.",
      "q.b2": "Tombol Sebelumnya kembali ke lagu terakhir, meski acak aktif.",
      "q.b3": "Putar otomatis mengisi hingga 60 lagu serupa.",
      "alt.queue": "Panel antrean lima bagian dengan Riwayat, Sedang diputar, Antrean berikutnya, dan Lanjutkan memutar",
      "more.title": "Dan juga",
      "o.t": "Offline & playlist lokal",
      "o.d": "Unduh lagu atau satu playlist sekaligus untuk diputar tanpa internet, simpan favorit, dan hapus kapan saja.",
      "p.t": "Rekomendasi pribadi di HP‑mu",
      "p.d": "Baris “Untukmu” dan Quick Picks 30 hari terakhir diracik lokal dari selera lagumu. Pilihan “Tidak tertarik” bisa dibatalkan.",
      "c.t": "Katalog YouTube lengkap",
      "c.d": "Tangga lagu, mood, genre di Jelajahi, pencarian cepat, dan radio lagu terkait mengikuti bahasa serta wilayahmu.",
      "t.t": "Tema gelap tenang & dua bahasa",
      "t.d": "Nyaman di mata dengan aksen lavender, timer tidur, serta dukungan penuh bahasa Indonesia dan Inggris.",
      "tr.title": "Jelas soal privasi",
      "tr1.c": "Tidak meminta akun",
      "tr1.e": "Tanpa login, iklan, atau analitik. Langsung putar lagu dari katalog publik YouTube dan lirik dari LRCLIB.",
      "tr1.l": "Baca kebijakan privasi",
      "tr2.c": "Datamu tetap di HP",
      "tr2.e": "Favorit, riwayat, playlist, dan selera musik disimpan lokal di perangkat, tidak pernah dikirim ke server pengembang.",
      "tr2.l": "Lihat data & koneksi jaringan",
      "tr3.c": "Tidak update diam-diam",
      "tr3.e": "Pembaruan hanya dicek sekali sehari dan tidak pernah diunduh sendiri. Setiap APK diverifikasi SHA-256 sebelum dipasang.",
      "tr3.l": "Baca proses rilis",
      "tr4.c": "Terbuka untuk diaudit",
      "tr4.e": "Kode sumbernya terbuka di bawah lisensi GNU GPL v3.0. Siapa pun bisa memeriksa atau ikut berkontribusi.",
      "tr4.l": "Buka repositori GitHub",
      "perm.sum": "Izin Android & detail teknis",
      "perm.net": "Internet & status jaringan",
      "perm.netv": "Untuk streaming musik, mencari lirik, dan mendeteksi mode offline.",
      "perm.bg": "Layanan latar belakang",
      "perm.bgv": "Agar musik tetap berputar saat layar mati atau pindah aplikasi.",
      "perm.notif": "Notifikasi (Android 13+)",
      "perm.notifv": "Menampilkan kontrol putar, jeda, favorit, dan ulang di panel notifikasi.",
      "perm.upd": "Pasang pembaruan (build GitHub)",
      "perm.updv": "Hanya dipakai saat kamu memilih memperbarui aplikasi setelah verifikasi SHA-256. Varian F-Droid tidak meminta izin ini.",
      "in.title": "Cara pasang Zyn",
      "s1.t": "Unduh APK", "s1.d": "Ketuk Unduh APK untuk mengambil rilis terbaru langsung dari GitHub Releases.",
      "s2.t": "Izinkan instal", "s2.d": "Buka file yang terunduh, lalu aktifkan “Instal aplikasi tidak dikenal” untuk browser yang kamu pakai.",
      "s3.t": "Buka & dengarkan", "s3.d": "Lewati setup singkat 3 langkah, lalu langsung putar lagu favoritmu.",
      "in.warn": "Peringatan keamanan dari browser atau Android itu wajar saat memasang APK di luar Play Store. Pilih “Tetap unduh” lalu izinkan pemasangan.",
      "in.trouble": "APK tidak mau terpasang?", "in.link": "Buka panduan pemecahan masalah",
      "spec.sum": "Spesifikasi lengkap",
      "spec.android": "7.0 (API 24) atau lebih baru",
      "spec.mem": "Memori", "spec.memv": "Disetel untuk 2–3 GB; diuji di Redmi 4A (1,8 GB)",
      "spec.dl": "Unduhan", "spec.dlv": "Sekitar 3 MB",
      "spec.acc": "Akun", "spec.accv": "Tidak perlu",
      "spec.net": "Jaringan", "spec.netv": "Perlu untuk streaming dan lirik; lagu terunduh diputar offline",
      "spec.lang": "Bahasa", "spec.langv": "Indonesia (default) dan Inggris",
      "spec.stack": "Teknologi", "spec.lic": "Lisensi",
      "fin.title": "Coba Zyn di HP‑mu sekarang",
      "fin.p": "Gratis, tanpa akun, tanpa iklan. Siap diputar dalam semenit.",
      "toast.dl": "Unduhan dimulai. Jika browser menampilkan peringatan file APK, pilih “Tetap unduh” lalu buka file untuk memasang.",
      "toast.close": "Tutup pemberitahuan",
      "ft.use": "Pakai", "ft.usage": "Panduan penggunaan", "ft.trouble": "Pemecahan masalah", "ft.privacy": "Privasi",
      "ft.build": "Bangun", "ft.arch": "Arsitektur", "ft.contrib": "Berkontribusi", "ft.security": "Keamanan",
      "ft.help": "Bantuan", "ft.disc": "Diskusi", "ft.issues": "Laporkan masalah", "ft.credits": "Kredit", "ft.donate": "Donasi",
      "foot.tag": "Pemutar YouTube Music ringan untuk Android RAM kecil. Gratis, tanpa iklan, dan open source.",
      "foot.maint": "Dikelola oleh", "foot.lic": "Berlisensi GNU GPL v3.0",
      "foot.disc": "Zyn tidak berafiliasi dengan YouTube, Google, atau LRCLIB."
    },
    en: {
      skip: "Skip to content",
      "meta.title": "Zyn – Lightweight YouTube Music for low-RAM Android",
      "nav.label": "Main navigation",
      "nav.how": "How it works", "nav.feat": "Features", "nav.trust": "Privacy", "nav.install": "Install",
      "lang.toEn": "Switch to English", "lang.toId": "Switch to Indonesian",
      "h.l1": "YouTube Music", "h.l2": "that feels light", "h.l3": "on low-RAM phones.",
      "h.sub": "YouTube Music player for Android 7–10 with 2–3 GB RAM. Lightweight, no account, and no ads.",
      "cta.download": "Download APK", "cta.header": "Download", "cta.source": "View source on GitHub", "cta.ask": "Ask on GitHub Discussions",
      "h.fact1": "Free & GPL-3.0", "h.fact2": "Android 7.0+", "h.size": "About 3 MB",
      "alt.home": "Zyn home with mood chips, quick access cards, Quick picks, and mini player",
      "m.aria": "Zyn uses about 46 MB of 1.8 GB of RAM when idle, about 2.5 percent.",
      "m.left": "Idle RAM", "m.midv": "~0.8 s", "m.mid": "Cold start time", "m.rn": "1.8 GB", "m.right": "Redmi 4A (2016) RAM",
      "m.note": "Roughly 2.5% of the 1.8 GB total RAM on a Redmi 4A (2016).",
      "how.tabs": "Setup and settings preview", "how.t1": "Setup", "how.t2": "Settings",
      "how.title": "Tuned for your phone",
      "how.p1": "On first launch, Zyn detects your device tier and picks the right cover size, cache, and motion budget.",
      "how.b1": "Lite mode turns on automatically on low-RAM phones.",
      "how.b2": "Three-step setup: device check, optional genres, optional artists.",
      "how.b3": "Every setting can be overridden manually anytime.",
      "alt.setup": "First-run setup with a device radar and recommendation seeds",
      "alt.settings": "Settings with quick toggle cards and Playback and Display rows",
      "feat.title": "Built for everyday listening",
      "g.t": "No silence between tracks",
      "g.p": "The next track is prepared early so music plays without pauses.",
      "g.b1": "Gapless on by default with 0% jank on track changes.",
      "g.b2": "Switch to 6-second crossfade, short fade, or direct cut.",
      "g.b3": "Wave seek bar and full controls right in the notification.",
      "alt.player": "Full player with artwork, wave seek bar, and transport controls",
      "ly.t": "Synced karaoke lyrics",
      "ly.p": "LRCLIB lyrics appear right inside the player with no app switching.",
      "ly.b1": "Highlights the active line and scrolls automatically.",
      "ly.b2": "Tap any line to jump straight to that moment.",
      "ly.b3": "Stays smooth and lightweight in lite mode.",
      "alt.lyrics": "Synchronized lyrics with the active karaoke line highlighted",
      "q.t": "A queue that stays put",
      "q.p": "Your listening order survives even when Android closes background apps.",
      "q.b1": "Five clear sections: History, Now playing, Next in queue, Continue playing, and Autoplay.",
      "q.b2": "Previous returns to the last song you heard, even with shuffle on.",
      "q.b3": "Autoplay fills up to 60 related tracks automatically.",
      "alt.queue": "Queue panel with five sections: History, Now playing, Next in queue, and Continue playing",
      "more.title": "Also included",
      "o.t": "Offline & local playlists",
      "o.d": "Download individual songs or whole playlists to listen offline, save favorites, and remove them anytime.",
      "p.t": "On-device recommendations",
      "p.d": "“For you” rows and 30-day Quick Picks are built locally from your listening. “Not interested” can always be undone.",
      "c.t": "Full YouTube catalog",
      "c.d": "Charts, moods, and genres in Explore, fast search, and related radio adapt to your app language and region.",
      "t.t": "Calm dark theme & two languages",
      "t.d": "Easy on the eyes with a lavender accent, sleep timer, and full Indonesian and English parity.",
      "tr.title": "Clear on privacy",
      "tr1.c": "No account needed",
      "tr1.e": "No login, ads, or analytics. Stream directly from YouTube's public catalog with lyrics from LRCLIB.",
      "tr1.l": "Read the privacy policy",
      "tr2.c": "Your data stays on the phone",
      "tr2.e": "Favorites, history, playlists, and taste stay local on your device, never sent to a developer server.",
      "tr2.l": "See data & network connections",
      "tr3.c": "No silent background updates",
      "tr3.e": "Updates are checked at most once a day and never downloaded automatically. Every APK is SHA-256 verified.",
      "tr3.l": "Read the release process",
      "tr4.c": "Open to audit",
      "tr4.e": "Fully open source under GNU GPL v3.0. Anyone can inspect the code or contribute.",
      "tr4.l": "Open GitHub repository",
      "perm.sum": "Android permissions & technical details",
      "perm.net": "Internet & network state",
      "perm.netv": "Used for streaming audio, fetching lyrics, and detecting offline mode.",
      "perm.bg": "Background playback service",
      "perm.bgv": "Keeps music playing when the screen is off or while using other apps.",
      "perm.notif": "Notifications (Android 13+)",
      "perm.notifv": "Shows play, pause, favorite, and repeat controls in the notification shade.",
      "perm.upd": "Install updates (GitHub build)",
      "perm.updv": "Used only when you choose to install a SHA-256-verified update. The F-Droid flavor omits this permission.",
      "in.title": "How to install Zyn",
      "s1.t": "Download the APK", "s1.d": "Tap Download APK to grab the latest release straight from GitHub Releases.",
      "s2.t": "Allow installation", "s2.d": "Open the downloaded file and enable “Install unknown apps” for your browser.",
      "s3.t": "Open & listen", "s3.d": "Breeze through the 3-step setup and start playing your favorite songs.",
      "in.warn": "Browser or Android security warnings are normal when installing an APK outside the Play Store. Tap “Download anyway” and allow install.",
      "in.trouble": "APK won't install?", "in.link": "Open the troubleshooting guide",
      "spec.sum": "Full specs",
      "spec.android": "7.0 (API 24) or newer",
      "spec.mem": "Memory", "spec.memv": "Tuned for 2–3 GB; tested on Redmi 4A (1.8 GB)",
      "spec.dl": "Download", "spec.dlv": "About 3 MB",
      "spec.acc": "Account", "spec.accv": "None",
      "spec.net": "Network", "spec.netv": "Needed for streaming and lyrics; downloaded songs play offline",
      "spec.lang": "Languages", "spec.langv": "Indonesian (default) and English",
      "spec.stack": "Stack", "spec.lic": "License",
      "fin.title": "Try Zyn on your phone today",
      "fin.p": "Free, no account, no ads. Ready to play in a minute.",
      "toast.dl": "Download started. If your browser warns about an APK file, tap “Download anyway” and open the file to install.",
      "toast.close": "Dismiss notice",
      "ft.use": "Use", "ft.usage": "Usage guide", "ft.trouble": "Troubleshooting", "ft.privacy": "Privacy",
      "ft.build": "Build", "ft.arch": "Architecture", "ft.contrib": "Contributing", "ft.security": "Security",
      "ft.help": "Help", "ft.disc": "Discussions", "ft.issues": "Report a problem", "ft.credits": "Credits", "ft.donate": "Donate",
      "foot.tag": "Lightweight YouTube Music player for low-RAM Android phones. Free, ad-free, and open source.",
      "foot.maint": "Maintained by", "foot.lic": "Licensed under GNU GPL v3.0",
      "foot.disc": "Zyn is not affiliated with YouTube, Google, or LRCLIB."
    }
  };

  let currentLang = "id";
  let apkBytes = null;

  /* ---------- Helpers ---------- */

  const formatMegabytes = (bytes, lang) => {
    const mb = (bytes / (1024 * 1024)).toFixed(1);
    return lang === "id" ? `${mb.replace(".", ",")} MB` : `${mb} MB`;
  };

  const renderApkSize = () => {
    if (typeof apkBytes !== "number" || apkBytes <= 0) return;
    const formatted = formatMegabytes(apkBytes, currentLang);
    document.querySelectorAll(".js-size").forEach((el) => {
      el.textContent = formatted;
    });
  };

  /* ---------- Language ---------- */

  const readStoredLang = () => {
    try {
      const v = window.localStorage.getItem(LANG_KEY);
      return v === "en" || v === "id" ? v : null;
    } catch {
      return null;
    }
  };

  const storeLang = (lang) => {
    try {
      window.localStorage.setItem(LANG_KEY, lang);
    } catch {
      /* Storage may be blocked; the preference just isn't persisted. */
    }
  };

  const detectLang = () =>
    readStoredLang() ?? ((navigator.language || "id").toLowerCase().startsWith("id") ? "id" : "en");

  const applyLang = (lang) => {
    currentLang = lang === "en" ? "en" : "id";
    const dict = I18N[currentLang] ?? I18N.id;
    document.documentElement.lang = currentLang;
    if (typeof dict["meta.title"] === "string") document.title = dict["meta.title"];

    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const text = dict[el.dataset.i18n];
      if (typeof text === "string") el.textContent = text;
    });
    document.querySelectorAll("[data-i18n-alt]").forEach((el) => {
      const text = dict[el.dataset.i18nAlt];
      if (typeof text === "string") el.setAttribute("alt", text);
    });
    document.querySelectorAll("[data-i18n-aria]").forEach((el) => {
      const text = dict[el.dataset.i18nAria];
      if (typeof text === "string") el.setAttribute("aria-label", text);
    });

    const toggle = document.getElementById("lang-toggle");
    const langLabel = document.getElementById("lang-label");
    if (toggle) {
      if (langLabel) langLabel.textContent = currentLang === "id" ? "EN" : "ID";
      toggle.setAttribute(
        "aria-label",
        currentLang === "id" ? dict["lang.toEn"] : dict["lang.toId"]
      );
      toggle.lang = currentLang === "id" ? "en" : "id";
    }

    renderApkSize();
  };

  const initLang = () => {
    applyLang(detectLang());
    document.getElementById("lang-toggle")?.addEventListener("click", () => {
      const next = currentLang === "id" ? "en" : "id";
      storeLang(next);
      applyLang(next);
    });
  };

  /* ---------- Header CTA visibility (show only after scrolling past hero CTA) ---------- */

  const initHeaderCta = () => {
    const header = document.getElementById("site-header");
    const headCta = header?.querySelector(".head-cta");
    const heroCta = document.querySelector(".hero .cta-row");
    if (!header || !heroCta || typeof IntersectionObserver === "undefined") return;

    const observer = new IntersectionObserver(
      (entries) => {
        const show = !(entries[0]?.isIntersecting ?? true);
        header.classList.toggle("show-cta", show);
        if (headCta) {
          headCta.setAttribute("tabindex", show ? "0" : "-1");
          headCta.setAttribute("aria-hidden", show ? "false" : "true");
        }
      },
      { threshold: 0 }
    );
    observer.observe(heroCta);
  };

  /* ---------- Seamless scroll reveal ---------- */

  const initReveal = () => {
    if (
      typeof IntersectionObserver === "undefined" ||
      window.matchMedia("(prefers-reduced-motion: reduce)").matches
    ) return;

    const targets = document.querySelectorAll(
      ".meter, .how, .feature, .subgrid-block, #privasi .icon-grid, #instal .steps, .final-inner"
    );
    if (targets.length === 0) return;

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          entry.target.classList.add("is-in");
          observer.unobserve(entry.target);
        });
      },
      { rootMargin: "0px 0px -48px 0px", threshold: 0.08 }
    );

    targets.forEach((el) => {
      el.classList.add("reveal");
      observer.observe(el);
    });
  };

  /* ---------- Mobile switcher for Setup / Settings ---------- */

  const initHowSwitch = () => {
    const tabs = Array.from(document.querySelectorAll("[data-how-tab]"));
    const panels = Array.from(document.querySelectorAll("[data-how-panel]"));
    if (tabs.length === 0 || panels.length === 0) return;

    const activate = (key) => {
      tabs.forEach((btn) => {
        const active = btn.dataset.howTab === key;
        btn.classList.toggle("is-active", active);
        btn.setAttribute("aria-selected", active ? "true" : "false");
      });
      panels.forEach((panel) => {
        panel.classList.toggle("is-shown", panel.dataset.howPanel === key);
      });
    };

    tabs.forEach((btn, index) => {
      btn.addEventListener("click", () => activate(btn.dataset.howTab));
      btn.addEventListener("keydown", (event) => {
        if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
        event.preventDefault();
        const nextIndex = event.key === "ArrowRight"
          ? (index + 1) % tabs.length
          : (index - 1 + tabs.length) % tabs.length;
        tabs[nextIndex].focus();
        activate(tabs[nextIndex].dataset.howTab);
      });
    });
  };

  /* ---------- Memory meter ----------
   * Draws the wave bar. 46 MB of a 1.8 GB phone is about 2.5%, which is exactly
   * one lit bar out of every 40, so each bucket keeps the proportion honest. */

  const METER_UNIT = 40;

  const barCountFor = (width) => (width < 520 ? METER_UNIT : width < 860 ? METER_UNIT * 2 : METER_UNIT * 3);

  const buildMeter = () => {
    const host = document.getElementById("meter-bars");
    if (!host) return;

    const count = barCountFor(host.clientWidth || window.innerWidth);
    if (Number(host.dataset.count) === count) return;
    host.dataset.count = String(count);

    const lit = count / METER_UNIT;
    let seed = 11;
    const next = () => {
      seed = (seed * 16807) % 2147483647;
      return seed / 2147483647;
    };

    const frag = document.createDocumentFragment();
    for (let i = 0; i < count; i += 1) {
      const bar = document.createElement("i");
      const swell = 0.5 + 0.5 * Math.sin(i / 5.3 + next() * 1.2);
      const height = i < lit ? 100 : Math.min(92, Math.round(20 + 65 * swell * (0.55 + 0.45 * next())));
      bar.style.setProperty("--h", `${height}%`);
      bar.style.setProperty("--d", `${i * 7}ms`);
      if (i < lit) bar.className = "on";
      frag.appendChild(bar);
    }
    host.replaceChildren(frag);
  };

  const initMeter = () => {
    buildMeter();
    let timer = 0;
    window.addEventListener("resize", () => {
      window.clearTimeout(timer);
      timer = window.setTimeout(buildMeter, 150);
    });
  };

  /* ---------- Download button & post-click reassurance ---------- */

  const isTrustedDownload = (value) => {
    try {
      const url = new URL(value);
      return url.protocol === "https:" && url.href.startsWith(ALLOWED_DOWNLOAD_PREFIX);
    } catch {
      return false;
    }
  };

  const fetchLatestRelease = async () => {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
    try {
      const res = await fetch(API_URL, {
        headers: { Accept: "application/vnd.github+json" },
        signal: controller.signal,
        credentials: "omit",
        referrerPolicy: "no-referrer"
      });
      if (!res.ok) throw new Error(`GitHub API responded with ${res.status}`);
      const data = await res.json();
      if (typeof data !== "object" || data === null) throw new Error("Unexpected payload");
      return data;
    } finally {
      clearTimeout(timer);
    }
  };

  const readCachedRelease = () => {
    try {
      const raw = window.sessionStorage.getItem(RELEASE_CACHE_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      if (!parsed || typeof parsed.ts !== "number" || Date.now() - parsed.ts > RELEASE_CACHE_TTL_MS) {
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  };

  const writeCachedRelease = (info) => {
    try {
      window.sessionStorage.setItem(RELEASE_CACHE_KEY, JSON.stringify({ ...info, ts: Date.now() }));
    } catch {
      /* Storage may be blocked; skip caching. */
    }
  };

  const applyReleaseInfo = (buttons, info) => {
    if (typeof info.size === "number" && info.size > 0) {
      apkBytes = info.size;
      renderApkSize();
    }
    buttons.forEach((button) => {
      if (info.url && isTrustedDownload(info.url)) button.setAttribute("href", info.url);
      const label = button.querySelector(".js-ver");
      if (label && info.tag && /^[\w.+-]+$/.test(info.tag)) {
        label.textContent = info.tag;
        label.hidden = false;
      }
    });
  };

  const initDownloadButtons = async () => {
    const buttons = document.querySelectorAll(".js-download");
    if (buttons.length === 0) return;

    const cached = readCachedRelease();
    if (cached) {
      applyReleaseInfo(buttons, cached);
      return;
    }

    try {
      const release = await fetchLatestRelease();
      const assets = Array.isArray(release.assets) ? release.assets : [];
      const apk = assets.find(
        (a) =>
          typeof a?.name === "string" &&
          a.name.toLowerCase().endsWith(".apk") &&
          isTrustedDownload(a.browser_download_url)
      );
      const tag = typeof release.tag_name === "string" ? release.tag_name.slice(0, 32) : "";
      const info = {
        tag: /^[\w.+-]+$/.test(tag) ? tag : "",
        url: apk ? apk.browser_download_url : "",
        size: apk && typeof apk.size === "number" && apk.size > 0 ? apk.size : null
      };
      if (info.tag || info.url) writeCachedRelease(info);
      applyReleaseInfo(buttons, info);
    } catch (err) {
      // The releases page is already set in the markup as the fallback.
      console.warn("Could not load latest release info:", err);
      buttons.forEach((button) => button.setAttribute("href", RELEASES_URL));
    }
  };

  const initDownloadToast = () => {
    const toast = document.getElementById("dl-toast");
    const closeBtn = document.getElementById("toast-close");
    if (!toast) return;

    let hideTimer = 0;
    const hide = () => {
      toast.hidden = true;
      window.clearTimeout(hideTimer);
    };

    closeBtn?.addEventListener("click", hide);
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && !toast.hidden) hide();
    });

    document.querySelectorAll(".js-download").forEach((button) => {
      button.addEventListener("click", () => {
        toast.hidden = false;
        window.clearTimeout(hideTimer);
        hideTimer = window.setTimeout(hide, 12000);
      });
    });
  };

  document.addEventListener("DOMContentLoaded", () => {
    initLang();
    initHeaderCta();
    initHowSwitch();
    initReveal();
    initMeter();
    initDownloadToast();
    void initDownloadButtons();
  });
})();
