# R8/ProGuard rules for «Куда Деньги».
#
# The app uses NO reflection and NO reflective JSON (all org.json is manual .opt*/.put calls),
# so aggressive shrinking is safe. Manifest-declared components (MainActivity, NotificationListener,
# KeepAliveService, InsightReceiver) are kept automatically by R8 from the merged manifest.
# Compose/AndroidX ship their own consumer ProGuard rules bundled in the AARs.

# Readable crash stack traces (line numbers) while still obfuscating the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
