-dontwarn okhttp3.**
-dontwarn okio.**
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Jaga kelas UI dan InnerTube tetap terpisah agar aturan baseline profile
# untuk composable dan parsing tetap bisa dipetakan R8 (bukan di-merge).
-keep,allowobfuscation class me.yoganata.zyn.ui.** { *; }
-keep,allowobfuscation class me.yoganata.zyn.data.remote.** { *; }
