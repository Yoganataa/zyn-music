-dontwarn okhttp3.**
-dontwarn okio.**
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep the UI and InnerTube classes separate so the baseline profile rules for
# composables and parsing stay mappable through R8 instead of being merged.
-keep,allowobfuscation class me.yoganata.zyn.ui.** { *; }
-keep,allowobfuscation class me.yoganata.zyn.data.remote.** { *; }
