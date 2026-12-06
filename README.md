# ListTugas - Pengelola Tugas Kuliah (Android + Firebase)

Aplikasi pengelola tugas kuliah sederhana berbasis Android (View XML & Kotlin) yang terintegrasi dengan Firebase Authentication, Cloud Firestore, dan Firebase Cloud Messaging (FCM).

## Fitur Utama
1. **Autentikasi Pengguna (Firebase Authentication)**
   - Pendaftaran akun baru (Register) dengan email dan password.
   - Masuk akun (Login) dengan sesi persisten (auto-login).
   - Keluar akun (Logout) dengan pembersihan back stack.
   - Pesan kesalahan ramah dalam Bahasa Indonesia.
   - Reset Password via email.
2. **Manajemen Tugas Realtime (Cloud Firestore)**
   - Membuat tugas baru dengan judul, mata kuliah, dan tanggal deadline (DatePickerDialog).
   - Mengubah tugas (Edit) dan menghapus tugas (Delete dengan konfirmasi).
   - Mengubah status tugas (Selesai/Belum) via CheckBox dengan indikator visual (teks dicoret dan redup).
   - Sinkronisasi realtime melalui `SnapshotListener`.
3. **Filter Tugas (Material ChipGroup)**
   - Menyaring daftar tugas: **Semua**, **Belum selesai**, dan **Selesai** secara realtime di sisi klien.
   - Tampilan *Empty State* yang adaptif sesuai filter aktif.
4. **Push Notification (Firebase Cloud Messaging - FCM)**
   - Pengambilan FCM Token otomatis dan dicetak ke Logcat dengan tag `FCMToken` untuk pengujian dari Firebase Console.
   - Penanganan notifikasi runtime permission untuk Android 13+ (POST_NOTIFICATIONS).
   - Menampilkan notifikasi di tray ketika pesan FCM diterima.

---

## Panduan Setup Firebase

1. **Daftarkan Aplikasi Android di Firebase Console**
   - Buka [Firebase Console](https://console.firebase.google.com/).
   - Buat atau pilih proyek Firebase Anda.
   - Tambahkan aplikasi Android dengan Package Name / Application ID: `id.ac.stmi.listtugas`.
   - Unduh file `google-services.json` dan letakkan di folder `app/` (`app/google-services.json`).

2. **Aktifkan Firebase Authentication**
   - Di Firebase Console, buka menu **Authentication** > **Get Started**.
   - Pada tab **Sign-in method**, aktifkan penyedia **Email/Password**.

3. **Buat Cloud Firestore Database**
   - Buka menu **Firestore Database** > **Create database**.
   - Pilih mode/lokasi database.
   - Buka tab **Rules** dan masukkan aturan keamanan berikut (file `firestore.rules` di root proyek):
     ```javascript
     rules_version = '2';
     service cloud.firestore {
       match /databases/{database}/documents {
         match /tasks/{taskId} {
           allow read, update, delete: if request.auth != null && request.auth.uid == resource.data.userId;
           allow create: if request.auth != null && request.auth.uid == request.resource.data.userId;
         }
       }
     }
     ```

4. **Uji Pengiriman Push Notification (FCM)**
   - Jalankan aplikasi pada emulator atau perangkat fisik.
   - Buka Logcat di Android Studio dan cari tag `FCMToken` untuk mendapatkan Token FCM:
     ```text
     === FCM TOKEN SUCCESS ===
     <token_fcm_anda>
     =========================
     ```
   - Di Firebase Console, buka menu **Engage** > **Messaging** > **Create your first campaign** > **Firebase Notification messages**.
   - Masukkan Judul & Teks Notifikasi, lalu klik **Send test message** dan masukkan token FCM dari Logcat.

---

## Keamanan & Kepatuhan
- File `google-services.json` telah ditambahkan ke `.gitignore`.
- Seluruh tugas Firestore difilter dan dilindungi berdasarkan `userId` pengguna yang sedang login.
