# XIOS Launcher

Launcher Android bergaya iOS dengan efek **Liquid Glass**, dibangun dengan Kotlin dan Jetpack Compose.
Pengembang: **SenzaProject**.

- `minSdk 26`, `targetSdk 35`, Kotlin 2.0.21, AGP 8.7.3, Compose BOM 2024.10.01
- Tanpa obfuscation, tanpa shrink, tanpa enkripsi atau proteksi dex apa pun (`isMinifyEnabled = false`)
- Ikon aplikasi: gambar rumah hijau dari `docs/icon-sumber.png` (adaptive icon + monokrom untuk themed icon)

## Build lewat GitHub

Workflow ada di `.github/workflows/build-apk.yml`. Setiap push ke `main` atau `master` akan:

1. menjalankan unit test (`LayoutOpsTest`, tidak menggagalkan build),
2. membuat APK release (ditandatangani dengan kunci debug agar bisa langsung dipasang),
3. mengunggahnya sebagai artifact `XIOS-Launcher` (berkas `XIOS-Launcher.apk`).

Unduh dari tab **Actions** -> run terbaru -> **Artifacts**.

Wrapper Gradle sengaja tidak disertakan; workflow memakai Gradle 8.10.2 lewat `gradle/actions/setup-gradle`.
Android Studio akan membuat wrapper sendiri saat proyek dibuka.

## Push dari Termux

```bash
cd XIOS-Launcher
git init
git config user.name "SenzaProject"
git add .
git commit -m "XIOS Launcher awal"
git branch -M main
git remote add origin https://github.com/SenzaProject/XIOS-Launcher.git
git push -u origin main
```

## Struktur (satu modul `app`, dipisah per package)

```
com.senzaproject.xios
├─ app/        Graph (DI sederhana), XiosRoot
├─ core/
│  ├─ model/   AppInfo, HomeItem, FolderEntity, WidgetEntity
│  ├─ data/    Room, DataStore, LayoutOps (logika layout murni), wallpaper
│  ├─ apps/    AppRepository (LauncherApps), IconLoader, Categorizer
│  └─ common/  Haptics, CrashLogger
├─ ui/
│  ├─ theme/   Theme, Motion (spring), GlassSurface
│  ├─ components/ HomeIcon, AppIconImage, FolderIcon, PageIndicator, kontrol
│  ├─ home/    HomeScreen, HomeViewModel, ContextMenu, GridMetrics
│  ├─ folder/  FolderOverlay
│  ├─ library/ App Library
│  ├─ search/  Spotlight
│  ├─ widgets/ Today View + AppWidgetHost
│  └─ settings/ Setelan
└─ feature/    gesture (satu handler pointer di level pager), badge, backup
```

## Cara kerja singkat

- **Layout**: `LayoutData` di ViewModel adalah satu-satunya sumber kebenaran. Setiap perubahan disimpan ke Room
  dalam satu transaksi (hapus lalu tulis ulang), jadi indeks unik `(page,row,col)` tidak pernah bentrok.
  Isi folder memakai `page = -1 - folderId`, dock `page = 1000000`, aplikasi yang dihapus dari Home `page = -2000000`.
- **Gestur**: satu `pointerInput` di pass Initial menangani tap, tekan-lama, drag, dan swipe vertikal.
  Posisi ikon dihitung dari `GridMetrics` yang sama dengan untuk menggambar, jadi hit-test tidak bergantung tampilan.
- **Kaca**: satu bitmap wallpaper kecil di-blur sekali (box blur), lalu tiap `GlassSurface` menggambar potongannya,
  ditambah tint, sorotan atas, tepi 1dp, dan bayangan. Tanpa blur (RAM kecil, hemat daya, dimatikan) jatuh ke gradien.
- **Wallpaper**: urutannya gambar pilihan di Setelan -> wallpaper sistem (jika bisa dibaca) -> wallpaper bawaan.
  Tidak butuh izin penyimpanan.
- **Pencarian**: Spotlight dan App Library memakai indeks lokal; tidak ada data yang dikirim keluar.

## Izin

`QUERY_ALL_PACKAGES` (daftar aplikasi), `READ_CONTACTS` (hanya diminta saat mencari kontak di Spotlight),
`REQUEST_DELETE_PACKAGES` (hapus aplikasi), `BIND_APPWIDGET` (widget), `EXPAND_STATUS_BAR`.
Badge notifikasi butuh akses notifikasi yang diberikan manual lewat Setelan.

## Lisensi pihak ketiga

Font Inter (SIL OFL 1.1), lisensi ada di `docs/Inter-LICENSE-OFL.txt`.
