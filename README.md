# Challenge Mod (Java Forge 1.20.1)

Port dari addon Bedrock **Challenge Mod Bedrock V3** (`scripts/main.js`) ke Minecraft Java Edition, Forge 1.20.1 (47.x).

## Cara membuat file .jar

Butuh: JDK 17 dan koneksi internet (Gradle akan mengunduh Forge, mappings, dan library Minecraft, sekitar 1-2 GB pada build pertama).

1. Ekstrak zip ini ke sebuah folder.
2. Buka terminal di folder tersebut, lalu jalankan:
   - Windows: `gradlew.bat build`
   - macOS/Linux: `./gradlew build`
   (Jika belum ada `gradlew`, jalankan `gradle wrapper --gradle-version 8.8` sekali lebih dulu, atau pakai `gradle build` dengan Gradle 8.x yang sudah terpasang.)
3. File jar hasil build ada di `build/libs/challengemod-forge-1.20.1-3.0.0.jar`. Salin ke folder `mods` di instance Forge 1.20.1.

Untuk mencoba langsung di lingkungan pengembangan: `gradlew runClient`.

## Isi proyek

| File | Fungsi |
|---|---|
| `ChallengeMod.java` | Entry point mod (`@Mod`). |
| `ChallengeManager.java` | Siklus permainan: elect, roll, choose, wait, spin, active, result. Juga event Forge (break, place, kill, login, respawn). |
| `Challenges.java` | Daftar 120 tantangan, urutan dan jumlahnya sama dengan versi Bedrock. |
| `Challenge.java` | Model satu tantangan dan matcher-nya. |
| `PatternTracker.java` | Logika pola build (up, side, down, line, circle, stairs, diag). |
| `ChairmanMenu.java` | Menu peti 6 baris berhalaman, pengganti ActionFormData Bedrock. |
| `Progress.java`, `Texts.java` | Progres pemain dan helper teks. |
| `META-INF/mods.toml` | Metadata mod. |

## Perbedaan dari versi Bedrock

- Form tantangan Chairman menjadi **peti (GUI) 3 halaman**, karena Java tidak punya ActionForm. Klik item untuk memilih, panah untuk ganti halaman. Jika menutup peti tanpa memilih, peti dibuka lagi setelah 1 detik, seperti retry di versi Bedrock.
- Suara pada Bedrock hanya terdengar oleh pemain tersebut; di Java suara terdengar oleh pemain di sekitarnya.
- Blok dan entitas memakai ID Java. Perbedaan kecil: `brick_block` menjadi `bricks`, `snow_layer` menjadi `snow`, dan `zombie_pigman` menjadi `zombified_piglin`.
- Bedrock `water` dan `flowing_water` dicek lewat fluid tag `minecraft:water` di Java.

## Catatan

Kode ini ditulis berdasarkan API Forge 1.20.1 (Mojang mappings). Belum dikompilasi terhadap Forge sungguhan. Build pertama mungkin menampilkan error kecil pada nama method atau package import. Jika itu terjadi, kirim pesan errornya dan perbaikannya biasanya satu baris.
